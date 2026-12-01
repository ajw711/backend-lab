
package com.lab.backend.redis.resilience;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest
class ProductWriteIntegrationTest {

    @Autowired
    private ProductWriteService productWriteService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private RedisFallbackCache redisCache;

    private Long productId;

    @BeforeEach
    void setUp() {
        Product product = productRepository.save(
                new Product("old-keyboard", 100)
        );
        productId = product.getId();
        reset(redisCache);
    }

    @Test
    void shouldInvalidateCacheAfterCommit() {
        productWriteService.changeProductName(productId, "new-keyboard");

        Product updatedProduct =
                productRepository.findById(productId).orElseThrow();

        assertThat(updatedProduct.getName()).isEqualTo("new-keyboard");
        verify(redisCache).delete("resilience:product:" + productId);
    }

    @Test
    void shouldNotInvalidateCacheWhenTransactionRollsBack() {
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {
            productWriteService.changeProductName(
                    productId, "rollback-keyboard"
            );
            status.setRollbackOnly();
        });

        Product product = productRepository.findById(productId).orElseThrow();

        assertThat(product.getName()).isEqualTo("old-keyboard");
        verify(redisCache, never())
                .delete("resilience:product:" + productId);
    }

    /*
     * 목적:
     * DB 커밋 이후 Redis 삭제가 실패하는 상황을 검증한다.
     *
     * 진행:
     * 1. Redis 삭제 요청에서 예외를 발생시킨다.
     * 2. 상품명 변경 서비스를 실행한다.
     * 3. DB 변경 결과와 Redis 삭제 호출을 검증한다.
     *
     * 예상 결과:
     * Redis 삭제 실패에도 DB 변경은 유지된다.
     *
     * 핵심:
     * AFTER_COMMIT 이후 Redis 장애는 DB 트랜잭션을 롤백하지 않는다.
     */
    @Test
    void shouldKeepDatabaseCommitWhenRedisInvalidationFails() {
        String key = "resilience:product:" + productId;

        doThrow(new DataAccessResourceFailureException("Redis unavailable"))
                .when(redisCache).delete(key);

        productWriteService.changeProductName(
                productId, "committed-keyboard"
        );

        Product product = productRepository.findById(productId).orElseThrow();

        assertThat(product.getName()).isEqualTo("committed-keyboard");
        verify(redisCache).delete(key);
    }
}
