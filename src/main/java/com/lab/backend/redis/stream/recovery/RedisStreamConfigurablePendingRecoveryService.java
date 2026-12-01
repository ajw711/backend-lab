package com.lab.backend.redis.stream.recovery;

import com.lab.backend.redis.stream.ack.RedisStreamAckConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
public class RedisStreamConfigurablePendingRecoveryService {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String RECOVERY_CONSUMER = "spring-recovery-consumer";

    private static final int BATCH_SIZE = 10;

    private final StreamOperations<String, String, String> streamOps;
    private final RedisStreamAckConsumer ackConsumer;
    private final Duration minIdleTime;

    public RedisStreamConfigurablePendingRecoveryService(
            StringRedisTemplate redisTemplate,
            RedisStreamAckConsumer ackConsumer,
            @Value("${redis.stream.pending.min-idle-time:60s}") Duration minIdleTime
    ) {
        // 타입을 명시해서 받아야 MapRecord<String, String, String> 으로 떨어진다.
        this.streamOps = redisTemplate.opsForStream();
        this.ackConsumer = ackConsumer;
        this.minIdleTime = minIdleTime;
    }

    /**
     * 설정된 유휴 시간 이상 Pending 상태인 메시지를 인계받아 재처리한다.
     *
     * @return 재처리 후 ACK까지 성공한 메시지 수
     */
    public int recoverAbandonedOrderEvents() {

        // 1. XPENDING — 유휴 시간 필터는 버전 의존성을 피하려고 애플리케이션에서 건다.
        PendingMessages pending =
                streamOps.pending(STREAM_KEY, GROUP_NAME, Range.unbounded(), BATCH_SIZE);

        if (pending == null || pending.isEmpty()) {
            return 0;
        }

        RecordId[] recordIds = pending.stream()
                .filter(pm -> pm.getElapsedTimeSinceLastDelivery().compareTo(minIdleTime) >= 0)
                .map(pm -> pm.getId())
                .toArray(RecordId[]::new);

        if (recordIds.length == 0) {
            return 0;
        }

        // 2. XCLAIM — min-idle을 Redis가 다시 검사하므로 동시 실행돼도 한 곳만 가져간다.
        List<MapRecord<String, String, String>> claimed =
                streamOps.claim(STREAM_KEY, GROUP_NAME, RECOVERY_CONSUMER, minIdleTime, recordIds);

        // 3. 재처리 — 성공(ACK)한 건만 센다.
        int recovered = 0;
        for (MapRecord<String, String, String> record : claimed) {
            if (ackConsumer.handle(record)) {
                recovered++;
            }
        }

        log.info("Pending 복구 - claimed: {}, recovered: {}", claimed.size(), recovered);
        return recovered;
    }
}