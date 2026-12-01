package com.lab.backend.redis.lock;

import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RedissonWatchdogExtensionServiceTest {

    @Autowired
    private RedissonWatchdogExtensionService redissonWatchdogExtensionService;

    @Autowired
    private RedissonClient redissonClient;

    /*
     * Redisson Watchdog 락 연장 확인 테스트
     *
     * leaseTime을 직접 지정하지 않고
     * Redisson 락을 획득한다.
     *
     * 별도 스레드에서 긴 작업을 실행하고,
     * 작업 중간에 동일한 lock key의 TTL을 확인한다.
     *
     * 작업이 계속 실행 중이라면
     * Watchdog이 락 만료시간을 주기적으로 연장한다.
     *
     * 따라서 작업 시간이 길어져도
     * lock key가 중간에 사라지지 않아야 한다.
     *
     * 결과:
     *
     * 작업 중 lock key가 존재한다.
     *
     * TTL도 0보다 큰 값으로 유지된다.
     *
     * 작업이 끝나면 unlock()이 실행되어
     * lock key가 삭제된다.
     *
     * 핵심:
     *
     * leaseTime을 직접 지정하지 않으면
     * Redisson Watchdog이 락 보유 상태를 감시하면서
     * 만료시간을 자동으로 연장한다.
     *
     * 따라서 작업 시간이 예상보다 길어져도
     * 작업 도중 락이 만료되는 문제를 줄일 수 있다.
     */
    @Test
    void keepsLockAliveDuringLongRunningTask() {
        Long productId = 1L;

        String lockKey =
                "lock:product:watchdog:" + productId;

        CompletableFuture<Void> future =
                CompletableFuture.runAsync(
                        () -> redissonWatchdogExtensionService
                                .holdLock(productId, 5_000)
                );

        try {
            Thread.sleep(1_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        RLock lock = redissonClient.getLock(lockKey);

        long ttl = lock.remainTimeToLive();

        assertThat(lock.isLocked()).isTrue();
        assertThat(ttl).isPositive();

        future.join();

        assertThat(lock.isLocked()).isFalse();
    }
}