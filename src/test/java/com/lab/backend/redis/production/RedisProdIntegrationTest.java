package com.lab.backend.redis.production;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("redis-prod")
class RedisProdIntegrationTest {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void productionRedisReadWriteDeleteTest() {
        /*
         * 목적:
         * 운영 Redis 프로필을 통한 Redis 연결과 기본 데이터 처리를 검증한다.
         *
         * 진행:
         * 1. UUID 기반 테스트 키를 생성한다.
         * 2. Redis에 문자열 데이터를 저장한다.
         * 3. 저장한 데이터를 조회하고 일치 여부를 검증한다.
         * 4. 테스트 데이터를 삭제하고 삭제 여부를 검증한다.
         *
         * 예상 결과:
         * Redis 저장, 조회, 삭제가 모두 성공한다.
         *
         * 핵심:
         * 운영 환경에서는 Redis 접속 정보를 환경변수로 변경할 수 있어야 한다.
         * 이번 테스트는 redis-prod 프로필의 연결 설정을 검증한다.
         */
        String key = "app:production:test:" + UUID.randomUUID();
        String value = "redis-production-ok";

        try {
            redisTemplate.opsForValue().set(key, value);

            String result = redisTemplate.opsForValue().get(key);

            assertThat(result).isEqualTo(value);
        } finally {
            redisTemplate.delete(key);
        }

        assertThat(redisTemplate.hasKey(key)).isFalse();
    }
}
