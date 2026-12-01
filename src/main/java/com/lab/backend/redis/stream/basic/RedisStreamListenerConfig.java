package com.lab.backend.redis.stream.basic;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;

import java.time.Duration;

/**
 * Redis Stream Consumer의 메시지 수신 환경을 구성한다.
 *
 * StreamMessageListenerContainer는 Redis Stream을 지속적으로 조회하여
 * 새로운 메시지가 존재하면 등록된 StreamListener에 전달한다.
 *
 * Consumer Group과 Consumer 이름을 지정하여
 * 그룹 내에서 메시지를 분배받도록 구성한다.
 */
@Configuration
@RequiredArgsConstructor
public class RedisStreamListenerConfig {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";
    private static final String CONSUMER_NAME = "spring-consumer-1";

    /**
     * Redis Stream 메시지 수신을 담당하는 Listener Container를 생성한다.
     *
     * [처리 흐름]
     * 1. RedisConnectionFactory로 Redis 연결을 준비한다.
     * 2. 메시지 조회 주기를 1초로 설정한다.
     * 3. Consumer Group과 Consumer 이름을 지정한다.
     * 4. Stream의 마지막 전달 위치 이후 새로운 메시지를 조회한다.
     * 5. 수신한 메시지를 RedisStreamConsumer에 전달한다.
     *
     * ReadOffset.lastConsumed():
     *   Consumer Group에서 마지막으로 전달한 위치를 기준으로
     *   아직 전달되지 않은 메시지를 읽도록 설정한다.
     *
     * @param connectionFactory Redis 연결 팩토리
     * @param redisStreamConsumer 메시지 수신 후 실행할 Consumer
     * @return Redis Stream 메시지 수신을 관리하는 Container
     */
    @Bean(initMethod = "start", destroyMethod = "stop")
    public StreamMessageListenerContainer<String, ?> redisStreamListenerContainer(
            RedisConnectionFactory connectionFactory,
            RedisStreamConsumer redisStreamConsumer
    ) {

        /*
         * Redis Stream 메시지 조회 옵션을 설정한다.
         *
         * pollTimeout:
         *   Redis에서 메시지를 조회할 때 사용하는 대기 시간이다.
         */
        StreamMessageListenerContainer.StreamMessageListenerContainerOptions<
                String,
                org.springframework.data.redis.connection.stream.MapRecord<String, String, String>
                > options =
                StreamMessageListenerContainer.StreamMessageListenerContainerOptions
                        .builder()
                        .pollTimeout(Duration.ofSeconds(1))
                        .build();

        /*
         * Redis 연결 정보와 조회 옵션을 이용해 Container를 생성한다.
         */
        StreamMessageListenerContainer<String,
                org.springframework.data.redis.connection.stream.MapRecord<String, String, String>>
                container = StreamMessageListenerContainer.create(
                connectionFactory,
                options
        );

        /*
         * Consumer Group에 속한 Consumer를 등록한다.
         *
         * ReadOffset.lastConsumed()를 사용하므로
         * 그룹에서 아직 전달하지 않은 메시지를 읽는다.
         */
        container.receive(
                Consumer.from(GROUP_NAME, CONSUMER_NAME),
                org.springframework.data.redis.connection.stream.StreamOffset.create(
                        STREAM_KEY,
                        ReadOffset.lastConsumed()
                ),
                redisStreamConsumer
        );

        return container;
    }
}