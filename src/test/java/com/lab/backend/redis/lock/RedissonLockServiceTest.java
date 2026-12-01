package com.lab.backend.redis.lock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedissonLockServiceTest {

    @Autowired
    private RedissonLockService redissonLockService;

    /*
     * Redisson 분산락 획득 및 해제 테스트
     *
     * 하나의 productId에 대해
     * Redisson RLock을 이용해 락 획득을 시도한다.
     *
     * lock key가 존재하지 않으면
     * tryLock()이 락을 획득한다.
     *
     * 비즈니스 로직이 끝난 뒤
     * finally에서 현재 스레드가 락을 보유하고 있는지 확인하고
     * unlock()을 수행한다.
     *
     * 결과:
     *
     * 락 획득 성공
     * -> true 반환
     *
     * 작업 종료
     * -> 락 해제
     *
     * 핵심:
     *
     * Redisson은 Redis 분산락 구현에 필요한
     * 락 소유권과 해제 처리를 RLock으로 추상화한다.
     *
     * 직접 SET NX와 DELETE를 조합하는 것보다
     * 실무에서는 검증된 라이브러리를 사용하는 편이 안전하다.
     */
    @Test
    void executeWithLock() {
        boolean result = redissonLockService.executeWithLock(1L);

        assertThat(result).isTrue();
    }

}