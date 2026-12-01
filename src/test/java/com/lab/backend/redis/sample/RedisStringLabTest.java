package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedisStringLabTest {

    @Autowired
    private RedisStringLab redisStringLab;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * Redis String 저장/조회 확인
     */
    @Test
    void saveAndGet() {
        String result = redisStringLab.saveAndGet();

        assertThat(result).isEqualTo("string");
    }

    /**
     * INCR 연산이 1씩 증가하는지 확인
     */
    @Test
    void incrementCounter() {
        Long first = redisStringLab.incrementCounter();
        Long second = redisStringLab.incrementCounter();

        assertThat(second).isEqualTo(first + 1);
    }

    /**
     * TTL이 설정된 Redis String 저장 확인
     */
    @Test
    void saveWithTtl() {
        redisStringLab.saveWithTtl();

        Long ttl = stringRedisTemplate.getExpire("sample:ttl");
        assertThat(ttl).isPositive();
    }

    /**
     * Redis Key의 TTL 제거 확인
     */
    @Test
    void removeTtl() {
        redisStringLab.saveWithTtl();

        Boolean result = redisStringLab.removeTtl();
        Long ttl = stringRedisTemplate.getExpire("sample:ttl");
        assertThat(result).isTrue();
        assertThat(ttl).isEqualTo(-1L);
    }
}