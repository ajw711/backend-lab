package com.lab.backend.redis.sentinel;


import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("sentinel")
class RedisSentinelIntegrationTest {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void sentinelPrimaryReadWriteTest() {
        /*
         * 목적:
         * Sentinel을 통한 Redis Primary 연결 및
         * String 데이터 쓰기/읽기 검증
         *
         * 흐름:
         * 1. 테스트용 Key 생성
         * 2. Redis에 데이터 저장
         * 3. Redis에서 데이터 조회
         * 4. 저장한 값과 조회한 값 비교
         *
         * 예상 결과:
         * - Redis 연결 성공
         * - 저장한 값과 조회한 값 일치
         *
         * 핵심:
         * 애플리케이션은 Primary 포트를 직접 지정하지 않고
         * Sentinel을 통해 현재 Primary를 검색한다.
         */
        String key = "sentinel:test:" + UUID.randomUUID();
        String value = "sentinel-primary-6382";

        redisTemplate.opsForValue().set(key, value);

        String result = redisTemplate.opsForValue().get(key);

        assertThat(result).isEqualTo(value);

        redisTemplate.delete(key);
    }
}