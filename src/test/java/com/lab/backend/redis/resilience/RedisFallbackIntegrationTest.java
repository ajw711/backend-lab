
package com.lab.backend.redis.resilience;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "app.redis.stream.consumer-group-initializer-enabled=false"
})
@Transactional
class RedisFallbackIntegrationTest {

    @Autowired
    private RedisFallbackService redisFallbackService;

    @Autowired
    private ProductRepository productRepository;

    @MockitoBean
    private RedisFallbackCache redisCache;

    private Long productId;

    private final String productName = "fallback-keyboard";

    /*
     * 목적:
     * 실제 DB에 테스트 상품을 저장한다.
     *
     * 진행:
     * 1. 테스트 상품을 DB에 저장한다.
     * 2. Redis Mock의 이전 호출 기록을 초기화한다.
     *
     * 예상 결과:
     * DB에 상품이 저장되고 각 테스트는 독립적으로 실행된다.
     *
     * 핵심:
     * DB는 실제 JPA Repository를 사용하고 Redis만 Mock 처리한다.
     */
    @BeforeEach
    void setUp() {

        Product product = productRepository.save(
                new Product(productName, 100)
        );

        productId = product.getId();

        reset(redisCache);
    }

    /*
     * 목적:
     * Cache Hit 상황을 검증한다.
     *
     * 진행:
     * 1. Redis Mock에서 상품명을 반환하도록 설정한다.
     * 2. 서비스를 호출한다.
     * 3. 반환값을 검증한다.
     *
     * 예상 결과:
     * DB를 조회하지 않고 Redis 값을 반환한다.
     *
     * 핵심:
     * 캐시가 존재하면 DB 조회를 생략한다.
     */
    @Test
    void shouldReturnCachedProductName() {

        when(redisCache.get("resilience:product:" + productId))
                .thenReturn(productName);

        String result =
                redisFallbackService.findProductName(productId);

        assertThat(result).isEqualTo(productName);

        verify(redisCache).get("resilience:product:" + productId);

        verify(redisCache, never())
                .set(anyString(), anyString());
    }

    /*
     * 목적:
     * Cache Miss 이후 DB 조회와 캐시 저장을 검증한다.
     *
     * 진행:
     * 1. Redis Mock에서 null을 반환하도록 설정한다.
     * 2. 서비스를 호출한다.
     * 3. DB 상품명이 반환되는지 확인한다.
     * 4. Redis 캐시 저장을 확인한다.
     *
     * 예상 결과:
     * DB 상품명이 반환되고 Redis에 저장된다.
     *
     * 핵심:
     * Cache Miss는 Redis 연결 장애가 아니다.
     */
    @Test
    void shouldLoadFromDatabaseAndPopulateCache() {

        when(redisCache.get("resilience:product:" + productId))
                .thenReturn(null);

        String result =
                redisFallbackService.findProductName(productId);

        assertThat(result).isEqualTo(productName);

        verify(redisCache).set(
                "resilience:product:" + productId,
                productName
        );
    }

    /*
     * 목적:
     * Redis 조회 장애 시 DB Fallback을 검증한다.
     *
     * 진행:
     * 1. Redis GET에서 연결 장애 예외를 발생시킨다.
     * 2. 서비스를 호출한다.
     * 3. DB 상품명이 반환되는지 확인한다.
     * 4. Redis SET을 호출하지 않았는지 확인한다.
     *
     * 예상 결과:
     * Redis 장애에도 DB 상품명이 반환된다.
     *
     * 핵심:
     * Redis 조회가 실패하면 DB를 직접 조회하고 캐시 저장을 생략한다.
     */
    @Test
    void shouldFallbackToDatabaseWhenRedisIsUnavailable() {

        when(redisCache.get("resilience:product:" + productId))
                .thenThrow(
                        new DataAccessResourceFailureException(
                                "Redis unavailable"
                        )
                );

        String result =
                redisFallbackService.findProductName(productId);

        assertThat(result).isEqualTo(productName);

        verify(redisCache).get("resilience:product:" + productId);

        verify(redisCache, never())
                .set(anyString(), anyString());
    }

    /*
     * 목적:
     * Redis 캐시 저장 장애 시에도 DB 결과를 반환하는지 검증한다.
     *
     * 진행:
     * 1. Redis GET은 Cache Miss를 반환한다.
     * 2. Redis SET은 장애 예외를 발생시킨다.
     * 3. 서비스 반환값을 검증한다.
     *
     * 예상 결과:
     * 캐시 저장 실패에도 DB 상품명이 반환된다.
     *
     * 핵심:
     * 캐시 저장 실패가 DB 조회 결과까지 실패시키면 안 된다.
     */
    @Test
    void shouldReturnDatabaseValueWhenCacheWriteFails() {

        when(redisCache.get("resilience:product:" + productId))
                .thenReturn(null);

        doThrow(
                new DataAccessResourceFailureException(
                        "Redis unavailable"
                )
        ).when(redisCache).set(
                "resilience:product:" + productId,
                productName
        );

        String result =
                redisFallbackService.findProductName(productId);

        assertThat(result).isEqualTo(productName);

        verify(redisCache).set(
                "resilience:product:" + productId,
                productName
        );
    }
}
