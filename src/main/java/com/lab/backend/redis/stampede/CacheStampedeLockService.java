package com.lab.backend.redis.stampede;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class CacheStampedeLockService {

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);
    private static final Duration LOCK_TTL = Duration.ofSeconds(3);

    private final StringRedisTemplate stringRedisTemplate;
    private final ProductRepository productRepository;

    /**
     * Redis 락을 이용해 Cache Stampede를 방지하며 상품 조회
     */
    public String getProduct(Long productId) {
        String cacheKey = "product:" + productId;
        String lockKey = "lock:product:" + productId;

        String cachedValue = stringRedisTemplate.opsForValue()
                .get(cacheKey);

        if (cachedValue != null) {
            return cachedValue;
        }


        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, "locked", LOCK_TTL);

        if (Boolean.TRUE.equals(acquired)) {
            try {
                String recheckedValue =stringRedisTemplate.opsForValue()
                        .get(cacheKey);

                if (recheckedValue != null) {
                    return recheckedValue;
                }

                Product product = productRepository.findById(productId)
                        .orElseThrow();

                stringRedisTemplate.opsForValue().
                        set(cacheKey, product.getName(), CACHE_TTL);

                return product.getName();
            } finally {
                stringRedisTemplate.delete(lockKey);
            }
        }

        return waitForCache(cacheKey);
    }

    /**
     * 다른 요청의 캐시 생성을 기다린 뒤 캐시 조회
     */
    private String waitForCache(String cacheKey) {
        for (int attempt = 0; attempt < 10; attempt++) {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }

            String cachedValue = stringRedisTemplate.opsForValue()
                    .get(cacheKey);

            if (cachedValue != null) {
                return cachedValue;
            }
        }
        throw new IllegalStateException("Cache load timeout");
    }

}
