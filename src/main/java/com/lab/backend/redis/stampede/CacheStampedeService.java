package com.lab.backend.redis.stampede;

import com.lab.backend.redis.Product;
import com.lab.backend.redis.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class CacheStampedeService {

    private final StringRedisTemplate stringRedisTemplate;
    private final ProductRepository productRepository;


    /**
     * 캐시 미스 시 원본 데이터를 조회하고 Redis에 저장
     */
    public String getProduct(Long productId) {
        String key = "product:" + productId;

        String cachedValue = stringRedisTemplate.opsForValue()
                .get(key);

        if (cachedValue != null) {
            return cachedValue;
        }

        Product product = productRepository.findById(productId)
                .orElseThrow();

        stringRedisTemplate.opsForValue()
                .set(key, product.getName(), Duration.ofSeconds(30));

        return product.getName();
    }

}
