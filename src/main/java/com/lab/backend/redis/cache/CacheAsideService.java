package com.lab.backend.redis.cache;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class CacheAsideService {

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * Redis 캐시에서 사용자 이름 조회
     */
    public String findName(Long userId) {
        String key = "cache:user:" + userId;

        return stringRedisTemplate.opsForValue().get(key);
    }

    /**
     * Cache Aside 방식으로 사용자 이름 조회
     */
    public String findNameCacheAside(Long userId) {
        String key = "cache:user:" + userId;

        String cacheValue = stringRedisTemplate.opsForValue().get(key);

        if (cacheValue != null) {
            return cacheValue;
        }

        String dbValue = "db-user-" + userId;

        stringRedisTemplate.opsForValue()
                .set(key, dbValue);
        return dbValue;
    }

    /**
     * 캐시 우선으로 사용자 이름 조회
     */
    public String getUserName(Long userId) {
        String key = "cache:user:" + userId;

        String cachedValue = stringRedisTemplate.opsForValue()
                .get(key);

        if (cachedValue != null) {
            return cachedValue;
        }

        String dbValue = "db-user-" + userId;

        stringRedisTemplate.opsForValue()
                .set(
                        key,
                        dbValue,
                        Duration.ofSeconds(30)
                );

        return dbValue;
    }

    /**
     * 사용자 이름 변경 후 관련 캐시 제거
     */
    public void updateUserName(Long userId, String name) {
       String key = "cache:user:" + userId;

        // 실제로는 DB UPDATE가 들어갈 자리
        System.out.println("DB UPDATE -> " + name);

        stringRedisTemplate.delete(key);
    }
}
