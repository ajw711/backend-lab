package com.lab.backend.redis.stream;

import com.lab.backend.redis.stream.ack.RedisStreamAckConsumer;
import com.lab.backend.redis.stream.recovery.RedisStreamConfigurablePendingRecoveryService;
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

@DataRedisTest(properties = {
        "spring.data.redis.port=6380",
        "redis.stream.pending.min-idle-time=1s"
})
@Import({
        RedisStreamConfigurablePendingRecoveryService.class,
        RedisStreamAckConsumer.class
})
class RedisStreamPendingRecoveryTest {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String ORIGINAL_CONSUMER = "spring-test-consumer";

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedisStreamConfigurablePendingRecoveryService recoveryService;

    private StreamOperations<String, String, String> streamOps;

    @BeforeEach
    void setUp() {
        streamOps = redisTemplate.opsForStream();

        // 스트림 키를 지우면 Consumer Group도 함께 사라진다.
        redisTemplate.delete(STREAM_KEY);

        streamOps.add(STREAM_KEY, Map.of("type", "created", "productId", "100"));
        streamOps.createGroup(STREAM_KEY, ReadOffset.from("0-0"), GROUP_NAME);
    }

    @Test
    void recoverPendingMessageAndAcknowledge() throws InterruptedException {

        // 1. 기존 Consumer가 수신만 하고 ACK하지 않는다.
        List<MapRecord<String, String, String>> received = streamOps.read(
                Consumer.from(GROUP_NAME, ORIGINAL_CONSUMER),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed())
        );

        assertThat(received).hasSize(1);
        MapRecord<String, String, String> receivedRecord = received.get(0);

        // 2. Pending 1건 확인
        assertThat(streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10).size())
                .isEqualTo(1);

        // 3. 최소 유휴 시간(1초)을 넘긴다.
        Thread.sleep(1_200);

        // 4. 복구 — 인계 + 재처리 + ACK까지 성공한 건수
        int recoveredCount = recoveryService.recoverAbandonedOrderEvents();
        assertThat(recoveredCount).isEqualTo(1);

        // 5. PEL에서 제거됨
        assertThat(streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), 10).size())
                .isZero();

        // 6. 원본 메시지는 ACK 후에도 스트림에 남아 있다.
        List<MapRecord<String, String, String>> streamRecords =
                streamOps.range(STREAM_KEY, Range.unbounded());

        assertThat(streamRecords).hasSize(1);
        assertThat(streamRecords.get(0).getId()).isEqualTo(receivedRecord.getId());
    }
}