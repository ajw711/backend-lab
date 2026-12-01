
package com.lab.backend.redis.resilience;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductWriteService {

    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;

    /*
     * 목적:
     * 상품명 변경과 캐시 무효화를 DB 커밋 기준으로 분리한다.
     *
     * 진행:
     * 1. DB 트랜잭션을 시작한다.
     * 2. 상품명을 변경한다.
     * 3. 상품 변경 이벤트를 발행한다.
     * 4. DB 커밋 이후 이벤트 리스너가 캐시를 삭제한다.
     *
     * 예상 결과:
     * 커밋 성공 시 캐시 삭제, 롤백 시 캐시 유지.
     *
     * 핵심:
     * Redis 캐시 삭제는 AFTER_COMMIT에서 수행한다.
     */
    @Transactional
    public void changeProductName(Long productId, String newName) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Product not found: " + productId
                        )
                );

        product.changeName(newName);

        eventPublisher.publishEvent(
                new ProductChangedEvent(productId)
        );
    }
}
