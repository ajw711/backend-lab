package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedisHashLabTest {

    @Autowired
    private RedisHashLab redisHashLab;

    /**
     * Redis Hash 저장/조회 확인
     */
    @Test
    void saveAndGetUser() {
        redisHashLab.saveUser();

        Map<Object, Object> result = redisHashLab.getUser();

        System.out.println(result);
    }

    /**
     * Redis Hash 특정 필드 조회 확인
     */
    @Test
    void getName() {
        redisHashLab.saveUser();

        Object name = redisHashLab.getName();

        assertThat(name).isEqualTo("won");
    }

    /**
     * Redis Hash 숫자 필드 증가 확인
     */
    @Test
    void incrementAge() {
        redisHashLab.saveUser();

        Long age = redisHashLab.incrementAge();

        assertThat(age).isEqualTo(21L);
    }
}