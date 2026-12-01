package com.lab.backend.redis.lock;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProductStockService {

    private final ProductRepository productRepository;

    /**
     * 상품 재고 감소
     */
    @Transactional
    public void decreaseStock(Long productId, int quantity) {
        Product product = productRepository.findById(productId)
                .orElseThrow();

        product.decreaseStock(quantity);
    }
}
