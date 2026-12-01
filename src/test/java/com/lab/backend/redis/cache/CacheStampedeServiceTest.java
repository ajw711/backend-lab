package com.lab.backend.redis.cache;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import com.lab.backend.redis.stampede.CacheStampedeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CacheStampedeServiceTest {

    @Autowired
    private CacheStampedeService cacheStampedeService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private Long productId;

    @BeforeEach
    void setUp() {
        stringRedisTemplate.delete("product:1");

        Product product = new Product("keyboard", 100);
        productId = productRepository.save(product).getId();

        stringRedisTemplate.delete("product:" + productId);
    }

    /*
     * Cache Stampede 발생 테스트
     *
     * 동일한 productId에 대해
     * 여러 요청을 동시에 실행한다.
     *
     * Redis 캐시는 비어 있는 상태다.
     *
     * 각 요청은 먼저 Redis를 조회한다.
     *
     * Cache MISS
     * -> ProductRepository 조회
     *
     * 첫 번째 요청이 Redis에 값을 저장하기 전에
     * 다른 요청들도 동시에 Cache MISS가 발생할 수 있다.
     *
     * 결과:
     * 동일한 상품에 대한 SELECT가
     * 여러 번 발생할 수 있다.
     *
     * 핵심:
     *
     * Cache Stampede는
     * 특정 캐시가 없거나 만료되는 순간
     * 다수의 요청이 동시에 원본 DB로 몰리는 문제다.
     */
    @Test
    void concurrentProductLookup() {
        stringRedisTemplate.delete("product:" + productId);

        List<CompletableFuture<String>> futures =
                IntStream.range(0, 10)
                        .mapToObj(i ->
                                CompletableFuture.supplyAsync(
                                        () -> cacheStampedeService.getProduct(productId)
                                )
                        )
                        .toList();

        futures.forEach(CompletableFuture::join);
    }


    /*
     * Cache Stampede 방지 테스트
     *
     * 동일한 productId에 대해
     * 10개의 요청을 동시에 실행한다.
     *
     * Redis 캐시는 비어 있는 상태다.
     *
     * 여러 요청이 동시에 Cache MISS가 발생하더라도
     * Redis 락은 한 요청만 획득할 수 있다.
     *
     * 락 획득 요청
     * -> 캐시 Double Check
     * -> DB 조회
     * -> Redis 저장
     * -> 락 해제
     *
     * 나머지 요청
     * -> 락 획득 실패
     * -> 캐시가 생성될 때까지 대기
     * -> Redis에서 값 조회
     *
     * 결과:
     *
     * 모든 요청은 동일한 상품명을 반환한다.
     *
     * SQL 로그에서는 이전 실험처럼
     * 동일 상품 SELECT가 여러 개 동시에 발생하지 않고
     * DB 조회가 크게 줄어드는 것을 확인한다.
     *
     * 핵심:
     *
     * Cache Stampede 방지의 핵심은
     * 캐시를 재생성하는 요청 수를 제한하는 것이다.
     *
     * 락을 획득한 요청만 원본 DB를 조회하고,
     * 나머지 요청은 생성된 캐시를 재사용한다.
     *
     * 또한 락 획득 후 반드시 캐시를 다시 확인하는
     * Double Check가 필요하다.
     */
    @Test
    void concurrentProductLookupWithLock() {
        String key = "product:" + productId;

        stringRedisTemplate.delete(key);
        stringRedisTemplate.delete("lock:product:" + productId);

        List<CompletableFuture<String>> futures =
                IntStream.range(0, 10)
                        .mapToObj(i ->
                                CompletableFuture.supplyAsync(
                                        () -> cacheStampedeService.getProduct(productId)
                                )
                        )
                        .toList();

        List<String> results = futures.stream()
                .map(CompletableFuture::join)
                .toList();

        assertThat(results)
                .hasSize(10)
                .containsOnly("keyboard");
    }
}