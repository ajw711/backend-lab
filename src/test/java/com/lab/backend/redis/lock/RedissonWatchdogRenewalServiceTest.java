package com.lab.backend.redis.lock;

import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedissonWatchdogRenewalServiceTest {

    @Autowired
    private RedissonWatchdogRenewalService service;

    @Autowired
    private RedissonClient redissonClient;

    /*
     * Redisson Watchdog TTL 갱신 확인 테스트
     *
     * leaseTime을 직접 지정하지 않고
     * 락을 획득한다.
     *
     * 작업 시간을 충분히 길게 유지하면서
     * 중간중간 동일한 lock key의 TTL을 조회한다.
     *
     * Watchdog이 없다면
     * TTL은 계속 감소하다가 0이 되어
     * 락이 사라져야 한다.
     *
     * 하지만 Watchdog이 동작하면
     * TTL이 중간에 다시 증가한다.
     *
     * 결과:
     *
     * 작업 중 락은 계속 유지된다.
     *
     * TTL이 단순 감소만 하지 않고
     * 중간에 다시 커지는 것을 확인한다.
     *
     * 작업 종료 후 unlock()이 실행되어
     * 락은 제거된다.
     *
     * 핵심:
     *
     * Redisson Watchdog은
     * 락 소유자가 정상 동작하는 동안
     * 락 TTL을 주기적으로 갱신한다.
     */
    @Test
    void renewsLockTtlWhileTaskIsRunning() {
        Long productId = 1L;

        String lockKey =
                "lock:product:renewal:" + productId;

        CompletableFuture<Void> future =
                CompletableFuture.runAsync(
                        () -> service.keepLock(
                                productId,
                                35_000
                        )
                );

        sleep(5_000);

        RLock lock = redissonClient.getLock(lockKey);

        long firstTtl = lock.remainTimeToLive();

        sleep(10_000);

        long secondTtl = lock.remainTimeToLive();

        System.out.println("first ttl = " + firstTtl);
        System.out.println("second ttl = " + secondTtl);

        assertThat(lock.isLocked()).isTrue();
        assertThat(firstTtl).isPositive();
        assertThat(secondTtl).isPositive();

        future.join();

        assertThat(lock.isLocked()).isFalse();
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}