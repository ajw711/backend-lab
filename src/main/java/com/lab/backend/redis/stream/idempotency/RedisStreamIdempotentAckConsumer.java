package com.lab.backend.redis.stream.idempotency;

import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Acquisition;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Status;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * RedisStreamAckConsumer에 중복 처리 방지를 더한 Consumer.
 *
 * 이전: 메시지가 오면 무조건 처리 후 ACK → 재전달 시 비즈니스 결과 중복
 * 이후: eventId 상태를 먼저 확인
 *   - 처음 → 처리 후 DONE 기록, ACK
 *   - DONE → 처리 건너뛰고 ACK만
 *   - 처리 중 → ACK 없이 Pending 유지
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStreamIdempotentAckConsumer
        implements StreamListener<String, MapRecord<String, String, String>> {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";

    private final StringRedisTemplate redisTemplate;
    private final RedisIdempotencyGuard idempotencyGuard;
    private final OrderEventProcessor processor;

    
    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        handle(message);
    }

    /** @return ACK로 정리됐으면 true, Pending으로 남겼으면 false */
    public boolean handle(MapRecord<String, String, String> message) {
        RecordId messageId = message.getId();
        Map<String, String> payload = message.getValue();

        // eventId가 없는 예전 메시지는 메시지 ID로 대체 (재전달 중복만 막힘)
        String eventId = payload.getOrDefault("eventId", messageId.getValue());

        Acquisition acquisition = idempotencyGuard.tryAcquire(eventId);

        if (acquisition.status() == Status.ALREADY_DONE) {
            log.info("이미 처리된 이벤트 - 건너뜀 - eventId: {}, messageId: {}", eventId, messageId);
            acknowledge(messageId);
            return true;
        }

        if (acquisition.status() == Status.IN_PROGRESS) {
            log.info("다른 워커가 처리 중 - Pending 유지 - eventId: {}, messageId: {}", eventId, messageId);
            return false;
        }

        try {
            processor.process(payload);
        } catch (Exception e) {
            idempotencyGuard.release(acquisition); // 재시도 허용
            log.error("주문 이벤트 처리 실패 - eventId: {}, messageId: {}", eventId, messageId, e);
            return false;
        }

        if (!idempotencyGuard.markDone(acquisition)) {
            log.warn("처리 중 TTL 초과로 소유권 상실 - 중복 처리 가능성 - eventId: {}", eventId);
        }

        acknowledge(messageId);
        log.info("주문 이벤트 처리 완료 - eventId: {}, messageId: {}", eventId, messageId);
        return true;
    }

    private void acknowledge(RecordId messageId) {
        redisTemplate.opsForStream().acknowledge(STREAM_KEY, GROUP_NAME, messageId);
    }
}