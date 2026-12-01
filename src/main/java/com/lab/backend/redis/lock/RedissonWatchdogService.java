package com.lab.backend.redis.lock;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedissonWatchdogService {

    private final RedissonClient redissonClient;
    private final ProductStockService productStockService;

    /**
     * Redisson Watchdog을 이용해
     * 작업 시간과 관계없이 재고 차감 구간을 보호
     */
    public boolean guardStockDeduction(Long productId, int quantity) {
        String lockKey = "lock:product:stock:watchdog:" + productId;

        RLock lock = redissonClient.getLock(lockKey);

        boolean locked = false;

        try {
            /*
             * leaseTime을 지정하지 않는다.
             *
             * 락을 획득하면 Redisson Watchdog이
             * 락 만료시간을 자동으로 연장한다.
             */
            locked = lock.tryLock(
                    1,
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