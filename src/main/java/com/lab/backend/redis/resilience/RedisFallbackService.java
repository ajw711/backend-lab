
package com.lab.backend.redis.resilience;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/*
 * 목적:
 * Redis 장애 상황에서도 DB 조회를 통해 상품명을 반환한다.
 *
 * 진행:
 * 1. Redis에서 상품명을 조회한다.
 * 2. Redis 조회 실패 시 DB에서 직접 조회한다.
 * 3. 캐시가 없으면 DB에서 조회한다.
 * 4. DB 조회 결과를 Redis에 저장한다.
 * 5. 캐시 저장 실패 시에도 DB 조회 결과를 반환한다.
 *
 * 예상 결과:
 * Redis 정상 및 장애 상황 모두 상품명을 반환한다.
 *
 * 핵심:
 * Cache Miss와 Redis 연결 장애는 서로 다르다.
 * Redis 장애 시 DB 결과를 반환하고 캐시 저장은 생략한다.
 */
@Service
@RequiredArgsConstructor
public class RedisFallbackService {

    private final RedisFallbackCache redisCache;
    private final ProductRepository productRepository;

    public String findProductName(Long productId) {

        String key = "resilience:product:" + productId;

        String cachedValue;

        try {
            cachedValue = redisCache.get(key);
        } catch (DataAccessException e) {
            return findNameFromDatabase(productId);
        }

        if (cachedValue != null) {
            return cachedValue;
        }

        String dbValue = findNameFromDatabase(productId);

        try {
            redisCache.set(key, dbValue);
        } catch (DataAccessException ignored) {
            // 캐시 저장에 실패해도 DB 조회 결과를 반환한다.
        }

        return dbValue;
    }

    private String findNameFromDatabase(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Product not found: " + productId
                        )
                );

        return product.getName();
    }
}
