package com.lab.backend.redis.pubsub;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RedisPubSubTest  {

    @Autowired
    private RedisPublisher redisPublisher;


    /*
     * Spring Redis Pub/Sub 기본 테스트
     *
     * Publisher가 order 채널에 메시지를 발행한다.
     *
     * RedisMessageListenerContainer는
     * order 채널을 구독하고 있다.
     *
     * 메시지가 발행되면
     * RedisSubscriber.receiveMessage()가 호출된다.
     *
     * 결과:
     *
     * 콘솔에
     * received message = created
     * 가 출력된다.
     *
     * 핵심:
     *
     * Publisher와 Subscriber는 직접 호출하지 않는다.
     *
     * Publisher
     * -> Redis order channel
     * -> Subscriber
     *
     * 구조로 메시지가 전달된다.
     */
    @Test
    void deliversPublishedOrderMessageToSubscriber() throws Exception {
        redisPublisher.publishOrderMessage("created");

        Thread.sleep(500);
    }

}