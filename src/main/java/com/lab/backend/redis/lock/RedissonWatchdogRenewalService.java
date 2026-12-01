package com.lab.backend.redis.lock;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class RedissonWatchdogRenewalService {


    private final RedissonClient redissonClient;

    /**
     * Watchdog TTL 갱신 확인을 위해
     * 일정 시간 동안 락을 유지
     */
    public void keepLock(Long productId, long workMillis) {
        RLock lock = redissonClient.getLock(
                "lock:product:renewal:" + productId
        );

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
