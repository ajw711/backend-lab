package com.lab.backend.redis.cache;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CacheAsideServiceTest {

    @Autowired
    private CacheAsideService cacheAsideService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;


    /**
     * Redis에 캐시가 존재하면 해당 값을 반환
     */
    @Test
    void cacheHit() {
        stringRedisTemplate.opsForValue()
                .set("cache:user:1", "won");

        String result = cacheAsideService.findName(1L);
        assertThat(result).isEqualTo("won");
    }

    /**
     * 캐시가 없으면 DB 조회 후 Redis에 저장
     */
    @Test
    void cacheMiss() {
        stringRedisTemplate.delete("cache:user:2");
        String result = cacheAsideService.findNameCacheAside(2L);

        String cacheValue = stringRedisTemplate.opsForValue()
                .get("cache:user:2");

        assertThat(result).isEqualTo("db-user-2");
        assertThat(cacheValue).isEqualTo("db-user-2");
    }

    @Test
    void shouldCacheUserNameWithTtl() {
        String key = "cache:user:3";

        stringRedisTemplate.delete(key);
        cacheAsideService.getUserName(3L);

        Long ttl = stringRedisTemplate.getExpire(key);
        assertThat(ttl).isPositive();
    }

    /**
     * 왜 Redis 값을 new-name으로 직접 UPDATE 안 하고 삭제하냐면,
     * DB와 Redis를 둘 다 수정하면 두 저장소의
     * 동기화 문제가 생길 수 있어서 보통 캐시는 지우고 다음 조회에서
     * 다시 채우는 방식이 단순하고 안전
     */
    @Test
    void updateUserName() {
        String key = "cache:user:1";

        stringRedisTemplate.opsForValue()
                .set(key, "old-name");

        cacheAsideService.updateUserName(1L, "new-name");

        String cacheValue = stringRedisTemplate.opsForValue()
                .get(key);

        assertThat(cacheValue).isNull();
    }
}