package com.lab.backend.redis.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SlidingWindowRateLimiterTest {

    @Autowired
    private SlidingWindowRateLimiter slidingWindowRateLimiter;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /*
     * Sliding Window Rate Limit 테스트
     *
     * 현재 시점 기준 최근 10초 동안
     * 최대 3개의 요청만 허용한다.
     *
     * 요청 시간은 Redis ZSET score에 저장한다.
     *
     * 새로운 요청이 들어오면
     * 10초보다 오래된 요청을 먼저 제거한다.
     *
     * 이후 현재 남아있는 요청 수를 확인한다.
     *
     * 첫 번째 요청:
     * -> 최근 요청 0개
     * -> 허용
     *
     * 두 번째 요청:
     * -> 최근 요청 1개
     * -> 허용
     *
     * 세 번째 요청:
     * -> 최근 요청 2개
     * -> 허용
     *
     * 네 번째 요청:
     * -> 최근 요청 3개
     * -> 차단
     *
     * 핵심:
     *
     * Fixed Window처럼 고정된 구간을 기준으로 하지 않고
     * 항상 현재 시점 기준 최근 N초를 계산한다.
     *
     * 따라서 Window 경계에서 요청이 몰리는 문제를
     * 줄일 수 있다.
     */
    @Test
    void blocksRequestBasedOnRecentWindow() {
        Long userId = 1L;

        String key = "rate-limit:sliding:user:" + userId;

        stringRedisTemplate.delete(key);

        boolean first =
                slidingWindowRateLimiter.allowRecentRequest(userId);

        boolean second =
                slidingWindowRateLimiter.allowRecentRequest(userId);

        boolean third =
                slidingWindowRateLimiter.allowRecentRequest(userId);

        boolean fourth =
                slidingWindowRateLimiter.allowRecentRequest(userId);

        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(third).isTrue();
        assertThat(fourth).isFalse();
    }
}