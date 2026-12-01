package com.lab.backend.common.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * Redis Stream Consumer Group을 초기화하는 설정 클래스.
 *
 * Consumer Group은 하나의 Stream을 여러 Consumer가 나누어 처리할 수 있도록
 * 메시지 전달 위치와 Pending 메시지 등의 처리 상태를 관리한다.
 *
 * 이 클래스에서는 애플리케이션 시작 시 Consumer Group을 생성한다.
 */
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "app.redis.stream",
        name = "consumer-group-initializer-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class RedisStreamConsumerConfig implements ApplicationRunner {

    private final StringRedisTemplate redisTemplate;

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";

    /**
     * 애플리케이션 시작 시 Consumer Group을 생성한다.
     *
     * [처리 흐름]
     * 1. orders Stream에 이미 존재하는 Consumer Group을 조회한다.
     * 2. spring-order-workers 그룹이 존재하는지 확인한다.
     * 3. 그룹이 없다면 메시지 ID 0부터 읽도록 생성한다.
     *
     * ReadOffset.from("0"):
     *   Stream에 이미 저장된 메시지부터 읽을 수 있도록 시작 위치를 지정한다.
     *
     * Consumer Group은 한 번 생성하면 Redis에 유지되므로
     * 애플리케이션을 재시작할 때마다 중복 생성하지 않도록 확인한다.
     *
     * @param args 애플리케이션 실행 인자
     */
    @Override
    public void run(ApplicationArguments args) {

        /*
         * orders Stream에 등록된 Consumer Group 목록을 조회한다.
         */
        boolean groupExists = redisTemplate.opsForStream()
                .groups(STREAM_KEY)
                .stream()
                .anyMatch(group -> GROUP_NAME.equals(group.groupName()));

        /*
         * 동일한 이름의 그룹이 없다면 새로 생성한다.
         */
        if (!groupExists) {
            redisTemplate.opsForStream()
                    .createGroup(
                            STREAM_KEY,
                            ReadOffset.from("0"),
                            GROUP_NAME
                    );
        }
    }
}