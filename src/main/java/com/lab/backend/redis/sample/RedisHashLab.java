package com.lab.backend.redis.sample;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class RedisHashLab {

    private final StringRedisTemplate stringRedisTemplate;


    /**
     * Redis Hash에 사용자 정보를 저장
     */
    public void saveUser() {
        stringRedisTemplate.opsForHash()
                .put("sample:user:1", "name", "won");

        stringRedisTemplate.opsForHash()
                .put("sample:user:1", "age", "20");
    }

    /**
     * Redis Hash 전체 필드 조회
     */
    public Map<Object, Object> getUser() {
        return stringRedisTemplate.opsForHash()
                .entries("sample:user:1");
    }

    /**
     * Redis Hash의 특정 필드 조회
     */
    public Object getName() {
        return stringRedisTemplate.opsForHash()
                .get("sample:user:1", "name");
    }

    /**
     * Redis Hash 숫자 필드 증가
     */
    public Long incrementAge() {
        return stringRedisTemplate.opsForHash()
                .increment("sample:user:1", "age", 1);
    }
}
