package com.lab.backend.redis.stream.idempotency;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 주문 이벤트 비즈니스 로직: 상품별 주문 수를 1 증가시킨다.
 * 중복 처리되면 이 값이 2 이상이 되므로 중복 처리 방지 검증에 쓴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCountProcessor implements OrderEventProcessor {

    public static final String COUNT_KEY_PREFIX = "product:order-count:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void process(Map<String, String> payload) {
        String type = payload.get("type");
        String productId = payload.get("productId");

        if (type == null || productId == null) {
            throw new IllegalArgumentException("필수 필드 누락: " + payload);
        }

        Long count = redisTemplate.opsForValue().increment(COUNT_KEY_PREFIX + productId);
        log.info("주문 수 증가 - productId: {}, count: {}", productId, count);
    }
}