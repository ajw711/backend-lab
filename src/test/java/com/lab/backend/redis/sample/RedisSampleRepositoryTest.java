package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@SpringBootTest
class RedisSampleRepositoryTest {

    @Autowired
    RedisSampleRepository repository;

    @Test
    void redisConnectionTest() {
        repository.save("sample:key", "hello");

        String value = repository.find("sample:key");

        assertThat(value).isEqualTo("hello");
    }
}