package com.lab.backend.redis.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LuaSlidingWindowRateLimiter {

    private static final long REQUEST_LIMIT = 3;
    private static final long WINDOW_MILLIS = 10_000;

    private final StringRedisTemplate stringRedisTemplate;

    private static final DefaultRedisScript<Long> SLIDING_WINDOW_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local key = KEYS[1]
                    local now = tonumber(ARGV[1])
                    local windowStart = tonumber(ARGV[2])
                    local limit = tonumber(ARGV[3])
                    local requestId = ARGV[4]
                    local ttl = tonumber(ARGV[5])

                    redis.call(
                        'ZREMRANGEBYSCORE',
                        key,
                        0,
                        windowStart
                    )

                    local count = redis.call(
                        'ZCARD',
                        key
                    )

                    if count >= limit then
                        return 0
                    end

                    redis.call(
                        'ZADD',
                        key,
                        now,
                        requestId
                    )

                    redis.call(
                        'PEXPIRE',
                        key,
                        ttl
                    )

                    return 1
                    """,
                    Long.class
            );

    /**
     * Lua Script로 Sliding Window Rate Limit 처리
     */
    public boolean allowSlidingRequest(Long userId) {
        String key = "rate-limit:lua:sliding:user:" + userId;

        long now = System.currentTimeMillis();
        long windowStart = now - WINDOW_MILLIS;

        Long result = stringRedisTemplate.execute(
                SLIDING_WINDOW_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(now),
                String.valueOf(windowStart),
                String.valueOf(REQUEST_LIMIT),
                UUID.randomUUID().toString(),
                String.valueOf(WINDOW_MILLIS)
        );

        return result != null && result == 1;
    }
}