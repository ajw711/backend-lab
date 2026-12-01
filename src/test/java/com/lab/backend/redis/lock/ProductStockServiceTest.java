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
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ProductStockServiceTest {

    @Autowired
    private RedissonLockService redissonLockService;

    @Autowired
    private ProductRepository productRepository;

    /*
     * Redisson 분산락 재고 차감 테스트
     *
     * 초기 상품 재고는 100개다.
     *
     * 동일한 productId에 대해
     * 10개의 요청을 동시에 실행한다.
     *
     * 각 요청은 재고를 1개씩 차감한다.
     *
     * 모든 요청은 같은 Redis lock key를 사용한다.
     *
     * 첫 번째 요청
     * -> Redisson 락 획득
     * -> 재고 차감 트랜잭션 실행
     * -> DB COMMIT
     * -> 락 해제
     *
     * 이후 요청들도
     * 앞선 요청의 락이 해제된 뒤
     * 순차적으로 임계구역에 진입한다.
     *
     * 결과:
     *
     * 초기 재고 100
     * 10개 요청이 각각 1개 차감
     * -> 최종 재고 90
     *
     * 핵심:
     *
     * 동일한 상품 재고 변경 구간을
     * Redis 분산락으로 보호하면
     * 여러 요청이 동시에 같은 재고를 수정하는 것을
     * 직렬화할 수 있다.
     *
     * 또한 실제 DB 변경은
     * 별도의 @Transactional 서비스에서 처리해
     * 트랜잭션 COMMIT 이후 락이 해제되도록 구성한다.
     */
    @Test
    void serializesConcurrentStockDeduction() {
        Product product = productRepository.save(
                new Product("keyboard", 100)
        );

        Long productId = product.getId();

        List<CompletableFuture<Boolean>> futures =
                IntStream.range(0, 10)
                        .mapToObj(i ->
                                CompletableFuture.supplyAsync(
                                        () -> redissonLockService
                                                .deductSafely(productId, 1)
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
