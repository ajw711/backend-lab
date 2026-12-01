package com.lab.backend.redis.sample;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class RedisListLab {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis List에 작업을 오른쪽부터 저장
     */
    public void saveJobs() {
        stringRedisTemplate.opsForList()
                .rightPush("sample:queue", "job1");

        stringRedisTemplate.opsForList()
                .rightPush("sample:queue", "job2");

        stringRedisTemplate.opsForList()
                .rightPush("sample:queue", "job3");
    }

    /**
     * Redis List 전체 조회
     */
    public List<String> getJobs() {
        return stringRedisTemplate.opsForList()
                .range("sample:queue", 0, -1);
    }

    /**
     * Redis List의 왼쪽에서 작업 하나 꺼내기
     */
    public String popJob() {
        return stringRedisTemplate.opsForList()
                .leftPop("sample:queue");
    }
}