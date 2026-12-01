package com.lab.backend.redis.pubsub;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RedisPublisher {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * order 채널에 메시지 발행
     */
    public void publishOrderMessage(String message) {
        stringRedisTemplate.convertAndSend(
                "order",
                message
        );
    }
}
