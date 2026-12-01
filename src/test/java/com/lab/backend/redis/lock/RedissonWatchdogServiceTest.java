package com.lab.backend.redis.lock;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RedissonWatchdogServiceTest {

    @Autowired
    private RedissonWatchdogService redissonWatchdogService;

    @Autowired
    private ProductRepository productRepository;

    /*
     * Redisson Watchdog 분산락 재고 차감 테스트
     *
     * 초기 상품 재고는 100개다.
     *
     * 동일한 productId에 대해
     * 10개의 요청을 동시에 실행한다.
     *
     * 각 요청은 동일한 Redis lock key를 사용하며
     * 재고를 1개씩 차감한다.
     *
     * 이번 실습에서는 고정 leaseTime을 지정하지 않는다.
     *
     * 락 획득:
     * -> Redisson Watchdog 동작
     * -> 락을 보유하는 동안 만료시간 자동 연장
     *
     * 재고 차감:
     * -> ProductStockService 호출
     * -> DB 트랜잭션 실행
     * -> COMMIT
     *
     * 작업 완료:
     * -> unlock()
     *
     * 결과:
     *
     * 초기 재고 100
     * 10개의 요청이 각각 1개 차감
     * -> 최종 재고 90
     *
     * 핵심:
     *
     * 고정 leaseTime을 사용하면
     * 실제 작업시간이 leaseTime을 초과했을 때
     * 작업 도중 락이 해제될 수 있다.
     *
     * Watchdog 방식은
     * 락 소유자가 정상적으로 동작하는 동안
     * 락 만료시간을 자동으로 연장한다.
     *
     * 따라서 실행시간을 정확히 예상하기 어려운
     * 임계구역을 보호할 때 사용할 수 있다.
     */
    @Test
    void protectStockWhileLockOwnerIsRunning() {
        Product product = productRepository.save(
                new Product("keyboard", 100)
        );

        Long productId = product.getId();

        List<CompletableFuture<Boolean>> futures =
                IntStream.range(0, 10)
                        .mapToObj(i ->
                                CompletableFuture.supplyAsync(
                                        () -> redissonWatchdogService
                                                .guardStockDeduction(
                                                        productId,
                                                        1
                                                )
                                )
                        )
                        .toList();

        List<Boolean> results = futures.stream()
                .map(CompletableFuture::join)
                .toList();

        Product result = productRepository.findById(productId)
                .orElseThrow();

        assertThat(results)
                .containsOnly(true);

        assertThat(result.getStock())
                .isEqualTo(90);
    }
}