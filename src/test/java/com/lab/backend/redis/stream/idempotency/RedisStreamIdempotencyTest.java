package com.lab.backend.redis.stream.idempotency;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataRedisTest(properties = "spring.data.redis.port=6380")
@Import({
        RedisStreamIdempotentAckConsumer.class,
        RedisIdempotencyGuard.class,
        OrderCountProcessor.class
})
class RedisStreamIdempotencyTest {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String CONSUMER_NAME = "spring-test-consumer";

    private static final String EVENT_ID = "order-event-1";
    private static final String PRODUCT_ID = "100";
    private static final String COUNT_KEY = OrderCountProcessor.COUNT_KEY_PREFIX + PRODUCT_ID;
    private static final String IDEMPOTENCY_KEY = RedisIdempotencyGuard.key(EVENT_ID);

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedisStreamIdempotentAckConsumer ackConsumer;

    private StreamOperations<String, String, String> streamOps;

    @BeforeEach
    void setUp() {
        streamOps = redisTemplate.opsForStream();

        // 스트림 키를 지우면 Consumer Group도 함께 사라진다.
        redisTemplate.delete(List.of(STREAM_KEY, COUNT_KEY, IDEMPOTENCY_KEY));
    }

    /**
     * 중복 발행: Publisher 재시도로 같은 eventId가 다른 메시지 ID로 두 번 들어온 상황
     */
    @Test
    void 같은_eventId로_두_번_발행돼도_한_번만_처리된다() {
        publish(Map.of("eventId", EVENT_ID, "type", "created", "productId", PRODUCT_ID));
        publish(Map.of("eventId", EVENT_ID, "type", "created", "productId", PRODUCT_ID));

        List<MapRecord<String, String, String>> records = createGroupAndRead();
        assertThat(records).hasSize(2);

        records.forEach(ackConsumer::handle);

        assertThat(redisTemplate.opsForValue().get(COUNT_KEY)).isEqualTo("1");
        assertThat(pendingCount()).isZero(); // 중복 메시지도 ACK로 정리됨
    }

    /**
     * 재전달: 같은 메시지를 Recovery가 다시 처리하는 상황
     */
    @Test
    void 같은_메시지가_재전달돼도_한_번만_처리된다() {
        publish(Map.of("eventId", EVENT_ID, "type", "created", "productId", PRODUCT_ID));
        MapRecord<String, String, String> record = createGroupAndRead().get(0);

        assertThat(ackConsumer.handle(record)).isTrue();
        assertThat(ackConsumer.handle(record)).isTrue();

        assertThat(redisTemplate.opsForValue().get(COUNT_KEY)).isEqualTo("1");
        assertThat(redisTemplate.opsForValue().get(IDEMPOTENCY_KEY))
                .isEqualTo(RedisIdempotencyGuard.DONE);
    }

    /**
     * 동시 처리: 다른 워커가 이미 PROCESSING 상태를 잡고 있는 상황
     */
    @Test
    void 다른_워커가_처리_중이면_ACK하지_않고_Pending으로_남긴다() {
        publish(Map.of("eventId", EVENT_ID, "type", "created", "productId", PRODUCT_ID));
        MapRecord<String, String, String> record = createGroupAndRead().get(0);

        redisTemplate.opsForValue().set(
                IDEMPOTENCY_KEY, RedisIdempotencyGuard.PROCESSING_PREFIX + "other-worker");

        assertThat(ackConsumer.handle(record)).isFalse();
        assertThat(redisTemplate.hasKey(COUNT_KEY)).isFalse();
        assertThat(pendingCount()).isEqualTo(1);
    }

    /**
     * 처리 실패: 처리 중 상태를 풀어야 이후 재시도가 가능하다.
     */
    @Test
    void 처리에_실패하면_처리_중_상태를_풀어_재시도를_허용한다() {
        publish(Map.of("eventId", EVENT_ID, "type", "created")); // productId 누락
        MapRecord<String, String, String> record = createGroupAndRead().get(0);

        assertThat(ackConsumer.handle(record)).isFalse();
        assertThat(redisTemplate.hasKey(IDEMPOTENCY_KEY)).isFalse();
        assertThat(pendingCount()).isEqualTo(1);
    }

    private void publish(Map<String, String> body) {
        streamOps.add(STREAM_KEY, body);
    }

    private List<MapRecord<String, String, String>> createGroupAndRead() {
        streamOps.createGroup(STREAM_KEY, ReadOffset.from("0-0"), GROUP_NAME);
        return streamOps.read(
                Consumer.from(GROUP_NAME, CONSUMER_NAME),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()));
    }

    private long pendingCount() {
        return streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10).size();
    }
}