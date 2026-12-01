package com.lab.backend.redis.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
@RequiredArgsConstructor
public class LuaFixedWindowRateLimiter {

    private static final long REQUEST_LIMIT = 3;
    private static final long WINDOW_SECONDS = 10;

    private final StringRedisTemplate stringRedisTemplate;

    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT =
            new DefaultRedisScript<>(
                    """
                    local count = redis.call('INCR', KEYS[1])

                    if count == 1 then
                        redis.call('EXPIRE', KEYS[1], ARGV[1])
                    end

                    return count
                    """,
                    Long.class
            );


    /**
     * Lua Script로 요청 횟수 증가와 TTL 설정을 원자적으로 처리
     */
    public boolean allowWithinWindow(Long userId) {
        String key = "rate-limit:lua:user:" + userId;

        Long requestCount = stringRedisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(WINDOW_SECONDS)
        );

        return requestCount != null
                && requestCount <= REQUEST_LIMIT;
    }
}
