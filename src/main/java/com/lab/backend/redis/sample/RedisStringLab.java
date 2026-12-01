package com.lab.backend.redis.sample;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RedisStringLab {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis String 저장/조회
     */
    public String saveAndGet() {
        stringRedisTemplate.opsForValue()
                .set("sample:string", "string");

        return stringRedisTemplate.opsForValue()
                .get("sample:string");
    }

    /**
     * Redis String 카운터를 원자적으로 1 증가
     */
    public Long incrementCounter() {
        return stringRedisTemplate.opsForValue()
                .increment("sample:counter");
    }

    /**
     * Redis String 값을 TTL과 함께 저장
     */
    public void saveWithTtl() {
        stringRedisTemplate.opsForValue()
                .set(
                        "sample:ttl",
                        "hello",
                        Duration.ofSeconds(10)
                );
    }

    /**
     * Redis Key의 TTL 제거
     */
    public Boolean removeTtl() {
        return stringRedisTemplate.persist("sample:ttl");
    }
}
