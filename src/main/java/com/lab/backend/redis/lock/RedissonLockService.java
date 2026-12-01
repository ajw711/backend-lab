package com.lab.backend.redis.lock;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedissonLockService {

    private final RedissonClient redissonClient;
    private final ProductStockService productStockService;

    /**
     * Redisson을 이용한 분산락 획득 및 해제
     */
    public boolean executeWithLock(Long productId) {
        String key =  "lock:product:" + productId;

        RLock lock = redissonClient.getLock(key);

        boolean acquired = false;

        try {
            acquired = lock.tryLock(
                    1,
                    5,
                    TimeUnit.SECONDS
            );

            if (!acquired) {
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }


    /**
     * Redisson 분산락으로 동일 상품의 재고 차감 구간 보호
     */
    public boolean deductSafely(Long productId, int quantity) {
        String lockKey = "lock:product:stock:" + productId;

        RLock lock = redissonClient.getLock(lockKey);

        boolean locked = false;

        try {
            locked = lock.tryLock(
                    1,
                    5,
                    TimeUnit.SECONDS
            );

            if (!locked) {
                return false;
            }

            productStockService.decreaseStock(
                    productId,
                    quantity
            );

            return true;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);

        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
