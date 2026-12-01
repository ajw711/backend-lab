
package com.lab.backend.redis.cluster;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("cluster")
class RedisClusterIntegrationTest {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void clusterPrimaryReadWriteTest() {
        /*
         * 목적:
         * Spring Boot가 Redis Cluster에 연결하고
         * 여러 키의 저장 및 조회를 정상 처리하는지 검증한다.
         *
         * 흐름:
         * 1. 테스트용 고유 키 생성
         * 2. Redis Cluster에 데이터 저장
         * 3. 저장한 데이터 조회
         * 4. 저장 결과 검증
         * 5. 테스트 데이터 삭제
         *
         * 기대 결과:
         * 모든 키의 저장 및 조회 성공
         *
         * 핵심:
         * Cluster 지원 클라이언트가 키의 Hash Slot을
         * 기준으로 담당 Master에 요청을 라우팅한다.
         */
        String suffix = UUID.randomUUID().toString();

        String userKey = "cluster:test:user:" + suffix;
        String orderKey = "cluster:test:order:" + suffix;
        String productKey = "cluster:test:product:" + suffix;

        try {
            redisTemplate.opsForValue().set(userKey, "backend");
            redisTemplate.opsForValue().set(orderKey, "completed");
            redisTemplate.opsForValue().set(productKey, "keyboard");

            assertThat(redisTemplate.opsForValue().get(userKey))
                    .isEqualTo("backend");

            assertThat(redisTemplate.opsForValue().get(orderKey))
                    .isEqualTo("completed");

            assertThat(redisTemplate.opsForValue().get(productKey))
                    .isEqualTo("keyboard");

        } finally {
            redisTemplate.delete(userKey);
            redisTemplate.delete(orderKey);
            redisTemplate.delete(productKey);
        }
    }
}
