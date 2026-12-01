package com.lab.backend.redis.stream.integration;

import com.lab.backend.redis.stream.idempotency.OrderCountProcessor;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard;
import com.lab.backend.redis.stream.idempotency.RedisStreamIdempotentAckConsumer;
import com.lab.backend.redis.stream.idempotency.RedisStreamIdempotentPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * 메시지 하나가 발행 → 수신 → 멱등성 확인 → 처리 → ACK → 장애 복구까지
 * 끊기지 않고 이어지는지 확인한다.
 * 각 단계의 세부 동작은 단계별 테스트에서 이미 검증했으므로 여기선 연결만 본다.
 */
@DataRedisTest(properties = {
        "spring.data.redis.port=6380",
        "redis.stream.pending.min-idle-time=1s"
})
@Import({
        RedisStreamIdempotentPublisher.class,
        RedisStreamIdempotentAckConsumer.class,
        RedisIdempotencyGuard.class,
        OrderCountProcessor.class,
        RedisStreamIdempotentPendingRecoveryService.class
})
class RedisStreamEndToEndTest {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String CRASHED_WORKER = "worker-1";
    private static final String LIVE_WORKER = "worker-2";

    private static final String EVENT_ID = "order-1";
    private static final long PRODUCT_ID = 100L;
    private static final String COUNT_KEY = "product:order-count:" + PRODUCT_ID;
    private static final String IDEMPOTENCY_KEY = "idempotency:order-event:" + EVENT_ID;

    private static final long IDLE_WAIT_MS = 1_200;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedisStreamIdempotentPublisher publisher;

    @Autowired
    private RedisStreamIdempotentAckConsumer consumer;

    @Autowired
    private RedisStreamIdempotentPendingRecoveryService recoveryService;

    /** 실제 로직을 감싸서 첫 호출만 실패시킨다. */
    @MockitoSpyBean
    private OrderCountProcessor processor;

    private StreamOperations<String, String, String> streamOps;

    @BeforeEach
    void setUp() {
        streamOps = redisTemplate.opsForStream();
        redisTemplate.delete(List.of(STREAM_KEY, COUNT_KEY, IDEMPOTENCY_KEY));
    }

    @Test
    void 발행부터_장애_복구까지_하나의_흐름으로_연결된다() throws InterruptedException {

        // ① 발행
        String messageId = publisher.publishOrderCreated(EVENT_ID, PRODUCT_ID);
        streamOps.createGroup(STREAM_KEY, ReadOffset.from("0-0"), GROUP_NAME);

        // ② 수신 후 ACK 전에 worker-1이 죽음 → Pending 등록
        List<MapRecord<String, String, String>> received = read(CRASHED_WORKER);
        assertThat(received).extracting(r -> r.getId().getValue()).containsExactly(messageId);
        assertThat(pendingOwner()).isEqualTo(CRASHED_WORKER);

        // ③ 복구 1차: 회수는 되지만 비즈니스 처리에서 일시 장애
        doThrow(new IllegalStateException("일시 장애"))
                .doCallRealMethod()
                .when(processor).process(anyMap());

        Thread.sleep(IDLE_WAIT_MS);
        assertThat(recoveryService.recoverAbandonedOrderEvents()).isZero();

        assertThat(pendingOwner()).isEqualTo(RedisStreamIdempotentPendingRecoveryService.RECOVERY_CONSUMER);
        assertThat(redisTemplate.hasKey(IDEMPOTENCY_KEY)).isFalse(); // 처리 중 상태 해제 → 재시도 가능
        assertThat(redisTemplate.hasKey(COUNT_KEY)).isFalse();

        // ④ 복구 2차: 다시 회수 → 처리 성공 → ACK
        Thread.sleep(IDLE_WAIT_MS);
        assertThat(recoveryService.recoverAbandonedOrderEvents()).isEqualTo(1);

        assertThat(pendingCount()).isZero();
        assertThat(redisTemplate.opsForValue().get(COUNT_KEY)).isEqualTo("1");
        assertThat(redisTemplate.opsForValue().get(IDEMPOTENCY_KEY)).isEqualTo("DONE");

        // ⑤ 같은 eventId 재발행 → 살아있는 Consumer가 받아서 건너뛰고 ACK
        publisher.publishOrderCreated(EVENT_ID, PRODUCT_ID);
        List<MapRecord<String, String, String>> duplicate = read(LIVE_WORKER);
        assertThat(duplicate).hasSize(1);

        assertThat(consumer.handle(duplicate.get(0))).isTrue();

        assertThat(pendingCount()).isZero();
        assertThat(redisTemplate.opsForValue().get(COUNT_KEY)).isEqualTo("1");

        // 비즈니스 로직 호출: 실패 1번 + 성공 1번, 중복 발행 때는 호출 안 됨
        verify(processor, times(2)).process(anyMap());
    }

    private List<MapRecord<String, String, String>> read(String consumerName) {
        return streamOps.read(
                Consumer.from(GROUP_NAME, consumerName),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()));
    }

    private String pendingOwner() {
        PendingMessages pending = streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10);
        assertThat(pending.size()).isEqualTo(1);
        return pending.get(0).getConsumerName();
    }

    private long pendingCount() {
        return streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10).size();
    }
}