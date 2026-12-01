package com.lab.backend.redis.lock;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DistributedLockService {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis SET NX 방식으로 락 획득
     */
    public boolean tryLock(String key) {
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(
                        key,
                        "locked",
                        Duration.ofSeconds(5)
                );

        return Boolean.TRUE.equals(acquired);
    }

    /**
     * Redis SET NX 방식으로 락 획득
     */
    public String acquireLock(String key) {
        String lockToken = UUID.randomUUID().toString();

        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(
                        key,
                        lockToken,
                        Duration.ofSeconds(5)
                );

        return Boolean.TRUE.equals(acquired)
                ? lockToken
                : null;
    }


    /**
     * 락 소유권을 확인한 뒤 해제
     */
    public boolean releaseLock(String key, String lockToken) {
        String currentToken = stringRedisTemplate.opsForValue()
                .get(key);

        if (!lockToken.equals(currentToken)) {
            return false;
        }

        return Boolean.TRUE.equals(
                stringRedisTemplate.delete(key)
        );
    }
}
