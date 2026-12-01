package com.lab.backend.redis.stream;

import com.lab.backend.redis.stream.basic.RedisStreamPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RedisStreamPublisherTest {

    @Autowired
    private RedisStreamPublisher redisStreamPublisher;

    @Test
    public void publisher() {
        redisStreamPublisher.publishOrderCreated(1L);
    }
}