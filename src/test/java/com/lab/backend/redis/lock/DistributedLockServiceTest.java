package com.lab.backend.redis.lock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DistributedLockServiceTest {

    @Autowired
    private DistributedLockService distributedLockService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /*
     * Redis 분산락 획득 테스트
     *
     * 동일한 lock key에 대해
     * 두 번 연속 락 획득을 시도한다.
     *
     * 첫 번째 요청:
     * -> key가 존재하지 않음
     * -> SET NX 성공
     * -> 락 획득 성공
     *
     * 두 번째 요청:
     * -> 동일한 key가 이미 존재
     * -> SET NX 실패
     * -> 락 획득 실패
     *
     * 결과:
     *
     * 첫 번째 tryLock()은 true
     * 두 번째 tryLock()은 false
     *
     * 핵심:
     *
     * Redis의 SET NX는
     * key가 존재하지 않을 때만 값을 저장한다.
     *
     * 따라서 동일한 lock key에 대해
     * 하나의 요청만 락을 획득하도록 만들 수 있다.
     */
    @Test
    void acquireLock() {
        String key = "lock:product:1";

        stringRedisTemplate.delete(key);

        boolean first = distributedLockService.tryLock(key);
        boolean second = distributedLockService.tryLock(key);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
    }


    /*
     * Redis 분산락 소유권 검증 테스트
     *
     * 하나의 요청이 lock key에 대해
     * 소유권 token을 포함한 락을 획득한다.
     *
     * 이후 실제 락 소유자가 아닌
     * 다른 token으로 락 해제를 시도한다.
     *
     * Redis에 저장된 token과
     * 해제 요청 token이 다르기 때문에
     * 락은 삭제되면 안 된다.
     *
     * 결과:
     *
     * 잘못된 token으로 releaseOwnedLock() 호출
     * -> false 반환
     *
     * Redis lock key
     * -> 그대로 존재
     *
     * 핵심:
     *
     * 분산락은 lock key만 존재한다고
     * 아무 요청이나 삭제하면 안 된다.
     *
     * 락을 획득할 때 발급받은 token을 기준으로
     * 자신이 소유한 락만 해제해야 한다.
     */
    @Test
    void rejectReleaseByDifferentOwner() {
        String key = "lock:product:2";

        stringRedisTemplate.delete(key);

        String lockToken =
                distributedLockService.acquireLock(key);

        boolean released =
                distributedLockService.releaseLock(
                        key,
                        "other-lock-token"
                );

        assertThat(lockToken).isNotNull();
        assertThat(released).isFalse();
        assertThat(stringRedisTemplate.hasKey(key)).isTrue();
    }


    /*
     * Redis 분산락 정상 해제 테스트
     *
     * 하나의 요청이 lock key에 대해
     * 소유권 token을 포함한 락을 획득한다.
     *
     * 락 획득 시 반환된 token을
     * 그대로 사용해 락 해제를 시도한다.
     *
     * Redis에 저장된 token과
     * 해제 요청 token이 동일하므로
     * 해당 락은 정상적으로 삭제된다.
     *
     * 결과:
     *
     * 자신의 token으로 releaseOwnedLock() 호출
     * -> true 반환
     *
     * Redis lock key
     * -> 삭제됨
     *
     * 핵심:
     *
     * 락을 획득한 요청은
     * 자신이 발급받은 token으로
     * 자신의 락만 해제해야 한다.
     */
    @Test
    void releaseLockByOwner() {
        String key = "lock:product:3";

        stringRedisTemplate.delete(key);

        String lockToken =
                distributedLockService.acquireLock(key);

        boolean released =
                distributedLockService.releaseLock(
                        key,
                        lockToken
                );

        assertThat(lockToken).isNotNull();
        assertThat(released).isTrue();
        assertThat(stringRedisTemplate.hasKey(key)).isFalse();
    }
}