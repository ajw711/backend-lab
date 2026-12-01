package com.lab.backend.redis.sample;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class RedisSetLab {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis Set에 기술 스택 저장
     */
    public void saveTech() {
        stringRedisTemplate.opsForSet()
                .add("sample:tech", "java", "spring", "redis");
    }

    /**
     * Redis Set 전체 조회
     */
    public Set<String> getTech() {
        return stringRedisTemplate.opsForSet()
                .members("sample:tech");
    }

    /**
     * 특정 값 존재 여부 확인
     */
    public Boolean containsTech(String tech) {
        return stringRedisTemplate.opsForSet()
                .isMember("sample:tech", tech);
    }
}