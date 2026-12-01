package com.lab.backend.redis.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LuaSlidingWindowRateLimiterTest {

    @Autowired
    private LuaSlidingWindowRateLimiter luaSlidingWindowRateLimiter;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /*
     * Lua 기반 Sliding Window Rate Limit 테스트
     *
     * 현재 시점 기준 최근 10초 동안
     * 최대 3개의 요청을 허용한다.
     *
     * Lua Script 내부에서
     *
     * 10초 이전 요청 삭제
     * -> 현재 요청 수 확인
     * -> 요청 허용 여부 판단
     * -> 현재 요청 추가
     * -> TTL 설정
     *
     * 을 하나의 Redis 작업으로 처리한다.
     *
     * 첫 요청:
     * -> 허용
     *
     * 두 번째 요청:
     * -> 허용
     *
     * 세 번째 요청:
     * -> 허용
     *
     * 네 번째 요청:
     * -> 현재 10초 이내 요청이 이미 3개
     * -> 차단
     *
     * 결과:
     *
     * 첫 세 요청은 true
     * 네 번째 요청은 false
     *
     * 핵심:
     *
     * Java에서
     * remove -> count -> add
     * 를 각각 실행하면 동시 요청 사이에
     * race condition이 발생할 수 있다.
     *
     * Lua Script로 묶으면
     * Redis 내부에서 해당 판단 과정을
     * 원자적으로 처리할 수 있다.
     */
    @Test
    void blocksRequestUsingAtomicSlidingWindow() {
        Long userId = 1L;

        String key =
                "rate-limit:lua:sliding:user:" + userId;

        stringRedisTemplate.delete(key);

        boolean first =
                luaSlidingWindowRateLimiter.allowSlidingRequest(userId);

        boolean second =
                luaSlidingWindowRateLimiter.allowSlidingRequest(userId);

        boolean third =
                luaSlidingWindowRateLimiter.allowSlidingRequest(userId);

        boolean fourth =
                luaSlidingWindowRateLimiter.allowSlidingRequest(userId);

        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(third).isTrue();
        assertThat(fourth).isFalse();
    }
}