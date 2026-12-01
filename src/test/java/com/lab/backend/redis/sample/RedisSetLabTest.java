package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedisSetLabTest {

    @Autowired
    private RedisSetLab redisSetLab;

    /**
     * Redis Set 저장/조회 확인
     */
    @Test
    void saveAndGetTech() {
        redisSetLab.saveTech();

        Set<String> result = redisSetLab.getTech();

        assertThat(result)
                .containsExactlyInAnyOrder("java", "spring", "redis");
    }

    /**
     * Redis Set 값 존재 여부 확인
     */
    @Test
    void containsTech() {
        redisSetLab.saveTech();

        Boolean result = redisSetLab.containsTech("java");

        assertThat(result).isTrue();
    }
}