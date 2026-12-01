package com.lab.backend.redis.stream.integration;

import com.lab.backend.redis.stream.idempotency.RedisStreamIdempotentAckConsumer;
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

/**
 * RedisStreamConfigurablePendingRecoveryService와 로직은 같고,
 * 회수한 메시지를 멱등 Consumer(RedisStreamIdempotentAckConsumer)로 넘긴다.
 *
 * 이전: 복구 → RedisStreamAckConsumer (중복 처리 방지 없음)
 * 이후: 복구 → RedisStreamIdempotentAckConsumer (eventId 확인 후 처리)
 */
@Slf4j
@Service
public class RedisStreamIdempotentPendingRecoveryService {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    static final String RECOVERY_CONSUMER = "spring-recovery-consumer";

    private static final int BATCH_SIZE = 10;

    private final StreamOperations<String, String, String> streamOps;
    private final RedisStreamIdempotentAckConsumer ackConsumer;
    private final Duration minIdleTime;

    public RedisStreamIdempotentPendingRecoveryService(
            StringRedisTemplate redisTemplate,
            RedisStreamIdempotentAckConsumer ackConsumer,
            @Value("${redis.stream.pending.min-idle-time:60s}") Duration minIdleTime
    ) {
        this.streamOps = redisTemplate.opsForStream();
        this.ackConsumer = ackConsumer;
        this.minIdleTime = minIdleTime;
    }

    /** @return 재처리 후 ACK까지 성공한 메시지 수 */
    public int recoverAbandonedOrderEvents() {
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

        List<MapRecord<String, String, String>> claimed =
                streamOps.claim(STREAM_KEY, GROUP_NAME, RECOVERY_CONSUMER, minIdleTime, recordIds);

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