package com.lab.backend.redis.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class FixedWindowRateLimiter {

    private static final int REQUEST_LIMIT = 3;
    private static final Duration WINDOW = Duration.ofSeconds(10);

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 일정 시간 동안 허용 가능한 요청 수 제한
     */
    public boolean allowRequest(Long userId) {
        String key = "rate-limit:user:" + userId;

        Long requestCount = stringRedisTemplate.opsForValue()
                .increment(key);

        if (requestCount != null && requestCount == 1) {
            stringRedisTemplate.expire(key, WINDOW);
        }

        return requestCount != null && requestCount <= REQUEST_LIMIT;
    }
}
