package com.lab.backend.redis.pubsub;

import org.springframework.stereotype.Component;

@Component
public class RedisSubscriber {

    /**
     * order 채널 메시지 수신
     */
    public void receiveMessage(String message) {
        System.out.println("received message: " + message);
    }
}
