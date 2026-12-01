package com.lab.backend.redis.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SlidingWindowRateLimiter {

    private static final long REQUEST_LIMIT = 3;
    private static final long WINDOW_MILLIS = 10_000;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 현재 시점 기준 최근 10초 요청 수를 계산해
     * 요청 허용 여부를 판단
     */
    public boolean allowRecentRequest(Long userId) {
        String key = "rate-limit:sliding:user:" + userId;

        long now = System.currentTimeMillis();
        long windowStart = now - WINDOW_MILLIS;

        stringRedisTemplate.opsForZSet()
                .removeRangeByScore(key, 0, windowStart);

        Long requestCount = stringRedisTemplate.opsForZSet()
                .zCard(key);

        if (requestCount != null && requestCount >= REQUEST_LIMIT) {
            return false;
        }

        String requestId = UUID.randomUUID().toString();

        stringRedisTemplate.opsForZSet()
                .add(key, requestId, now);

        stringRedisTemplate.expire(
                key,
                Duration.ofMillis(WINDOW_MILLIS)
        );

        return true;
    }
}