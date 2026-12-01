package com.lab.backend.redis.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LuaFixedWindowRateLimiterTest {

    @Autowired
    private LuaFixedWindowRateLimiter luaFixedWindowRateLimiter;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /*
     * Lua 기반 Fixed Window Rate Limit 테스트
     *
     * 한 사용자는 10초 동안
     * 최대 3개의 요청만 허용한다.
     *
     * Lua Script 내부에서
     * INCR과 EXPIRE를 함께 처리한다.
     *
     * 첫 요청:
     * -> INCR
     * -> count = 1
     * -> EXPIRE 10초 설정
     *
     * 두 번째 요청:
     * -> count = 2
     * -> 허용
     *
     * 세 번째 요청:
     * -> count = 3
     * -> 허용
     *
     * 네 번째 요청:
     * -> count = 4
     * -> 차단
     *
     * 결과:
     *
     * 첫 세 요청은 허용되고
     * 네 번째 요청은 거부된다.
     *
     * 핵심:
     *
     * 기존 방식은 INCR과 EXPIRE가
     * 별도의 Redis 명령이었다.
     *
     * Lua Script를 사용하면
     * 요청 횟수 증가와 최초 TTL 설정을
     * Redis 내부에서 원자적으로 처리할 수 있다.
     */
    @Test
    void blocksRequestUsingAtomicWindowCounter() {
        Long userId = 1L;

        String key = "rate-limit:lua:user:" + userId;

        stringRedisTemplate.delete(key);

        boolean first =
                luaFixedWindowRateLimiter.allowWithinWindow(userId);

        boolean second =
                luaFixedWindowRateLimiter.allowWithinWindow(userId);

        boolean third =
                luaFixedWindowRateLimiter.allowWithinWindow(userId);

        boolean fourth =
                luaFixedWindowRateLimiter.allowWithinWindow(userId);

        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(third).isTrue();
        assertThat(fourth).isFalse();
    }
}