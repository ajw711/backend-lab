package com.lab.backend.redis.sample;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class RedisSortedSetLab {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis Sorted Set에 사용자 점수 저장
     */
    public void saveRanking() {
        stringRedisTemplate.opsForZSet()
                .add("sample:ranking", "user1", 100);

        stringRedisTemplate.opsForZSet()
                .add("sample:ranking", "user2", 300);

        stringRedisTemplate.opsForZSet()
                .add("sample:ranking", "user3", 200);
    }

    /**
     * Redis Sorted Set 전체 순위를 높은 점수순으로 조회
     */
    public Set<String> getRanking() {
        return stringRedisTemplate.opsForZSet()
                .reverseRange("sample:ranking", 0, -1);
    }

    /**
     * 특정 사용자의 점수 조회
     */
    public Double getScore(String userId) {
        return stringRedisTemplate.opsForZSet()
                .score("sample:ranking", userId);
    }
}