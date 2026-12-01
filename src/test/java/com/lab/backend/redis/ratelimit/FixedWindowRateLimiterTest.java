package com.lab.backend.redis.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class FixedWindowRateLimiterTest {

    @Autowired
    private FixedWindowRateLimiter fixedWindowRateLimiter;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;


    /*
     * Fixed Window Rate Limit 테스트
     *
     * 한 사용자는 10초 동안
     * 최대 3개의 요청만 허용한다.
     *
     * 요청이 들어올 때마다
     * Redis INCR로 요청 횟수를 증가시킨다.
     *
     * 첫 요청:
     * -> count = 1
     * -> TTL 10초 설정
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
     * -> 제한 초과
     * -> 거부
     *
     * 핵심:
     *
     * Redis INCR은 원자적으로 실행되므로
     * 여러 요청이 동시에 들어와도
     * 요청 횟수를 안전하게 증가시킬 수 있다.
     *
     * TTL이 만료되면 key가 삭제되고
     * 새로운 Window에서 다시 요청을 허용한다.
     */
    @Test
    void blocksRequestAfterWindowLimitExceeded() {
        Long userId = 1L;

        String key = "rate-limit:user:" + userId;

        stringRedisTemplate.delete(key);

        boolean first = fixedWindowRateLimiter.allowRequest(userId);
        boolean second = fixedWindowRateLimiter.allowRequest(userId);
        boolean third = fixedWindowRateLimiter.allowRequest(userId);
        boolean fourth = fixedWindowRateLimiter.allowRequest(userId);

        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(third).isTrue();
        assertThat(fourth).isFalse();
    }
}