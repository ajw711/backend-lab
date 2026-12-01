
package com.lab.backend.redis.stream.ack;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

import java.time.Duration;

/**
 * ACK Consumer 전용 Redis Stream Listener 설정.
 *
 * 기존 RedisStreamListenerConfig와 독립적으로 동작한다.
 * 기존 Consumer와 동일한 Consumer Group을 사용하지만
 * Consumer 이름을 별도로 지정한다.
 */
@Configuration
@RequiredArgsConstructor
public class RedisStreamAckListenerConfig {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String CONSUMER_NAME = "spring-ack-consumer";

    /**
     * ACK Consumer의 메시지 수신 Container를 생성한다.
     *
     * [처리 흐름]
     * 1. Redis 연결 팩토리와 조회 옵션으로 Container를 생성한다.
     * 2. Consumer Group과 Consumer 이름을 지정한다.
     * 3. 아직 전달되지 않은 메시지를 조회하도록 등록한다.
     * 4. 수신 메시지를 RedisStreamAckConsumer에 전달한다.
     *
     * @param connectionFactory Redis 연결 팩토리
     * @param ackConsumer ACK 처리 Consumer
     * @return ACK Consumer 전용 Listener Container
     */
    @Bean(initMethod = "start", destroyMethod = "stop")
    public StreamMessageListenerContainer<String, MapRecord<String, String, String>>
    redisStreamAckListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisStreamAckConsumer ackConsumer
    ) {

        var options = StreamMessageListenerContainer
                .StreamMessageListenerContainerOptions
                .<String, MapRecord<String, String, String>>builder()
                .pollTimeout(Duration.ofSeconds(1))
                .build();

        var container = StreamMessageListenerContainer.create(
                connectionFactory,
                options
        );

        container.receive(
                Consumer.from(GROUP_NAME, CONSUMER_NAME),
                StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()),
                ackConsumer
        );

        return container;
    }
}
