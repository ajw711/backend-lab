package com.lab.backend.redis.lock;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedissonWatchdogExtensionService {

    private final RedissonClient redissonClient;

    /**
     * Watchdog이 활성화된 상태에서
     * 락을 오래 유지하는 작업 수행
     */
    public void holdLock(Long productId, long workMillis) {
        String lockKey = "lock:product:watchdog:" + productId;

        RLock lock = redissonClient.getLock(lockKey);

        boolean locked = false;

        try {
            locked = lock.tryLock(
                    1,
                    TimeUnit.SECONDS
            );

            if (!locked) {
                throw new IllegalStateException("Lock acquisition failed");
            }

            Thread.sleep(workMillis);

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