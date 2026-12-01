package com.lab.backend.redis.stream.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * RedisStreamPublisher와 달리 메시지에 eventId를 포함해 발행한다.
 * Consumer는 eventId로 중복 처리 여부를 판단한다.
 */
@Component
@RequiredArgsConstructor
public class RedisStreamIdempotentPublisher {

    private static final String STREAM_KEY = "orders";

    private final StringRedisTemplate redisTemplate;

    /** eventId를 새로 만든다. 호출부가 재시도하면 eventId가 바뀌어 중복 발행은 못 막는다. */
    public String publishOrderCreated(Long productId) {
        return publishOrderCreated(UUID.randomUUID().toString(), productId);
    }

    /** 주문 ID처럼 비즈니스에서 나온 키를 eventId로 쓰면 중복 발행도 걸러진다. */
    public String publishOrderCreated(String eventId, Long productId) {
        Map<String, String> message = Map.of(
                "eventId", eventId,
                "type", "created",
                "productId", String.valueOf(productId)
        );

        MapRecord<String, String, String> record =
                StreamRecords.newRecord().in(STREAM_KEY).ofMap(message);

        return redisTemplate.opsForStream().add(record).getValue();
    }
}