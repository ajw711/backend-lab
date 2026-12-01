package com.lab.backend.redis.stream.concurrency;

import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Acquisition;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Status;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.UUID;

/**
 * 경쟁 조건을 보여주기 위한 "잘못된" 구현. 운영 코드에 쓰지 않는다.
 *
 * RedisIdempotencyGuard와 키/값 규칙은 같지만,
 * 상태 전이 하나를 여러 Redis 명령으로 나눠 실행한다.
 * 명령 사이 틈에 테스트가 끼어들 수 있도록 RaceHook을 둔다.
 */
public class NaiveIdempotencyGuard {

    public static final String KEY_PREFIX = "idempotency:order-event:";
    public static final String DONE = "DONE";
    public static final String PROCESSING_PREFIX = "PROCESSING:";

    private final StringRedisTemplate redisTemplate;
    private final Duration processingTtl;
    private final Duration doneTtl;

    private volatile RaceHook hook = point -> { };

    public NaiveIdempotencyGuard(StringRedisTemplate redisTemplate,
                                 Duration processingTtl,
                                 Duration doneTtl) {
        this.redisTemplate = redisTemplate;
        this.processingTtl = processingTtl;
        this.doneTtl = doneTtl;
    }

    /** 테스트 전용: 명령 사이 틈에서 실행할 동작 */
    void setHook(RaceHook hook) {
        this.hook = hook;
    }

    /**
     * ① GET으로 확인 → ② SET으로 기록 → ③ EXPIRE로 만료 설정
     * ①~② 사이: 다른 워커도 "없음"을 볼 수 있다. (경쟁 조건 1)
     * ②~③ 사이: 죽으면 TTL 없는 키가 남는다. (경쟁 조건 2)
     */
    public Acquisition tryAcquire(String eventId) {
        String key = key(eventId);

        String current = redisTemplate.opsForValue().get(key);          // ①
        hook.at(Point.ACQUIRE_AFTER_CHECK);

        if (DONE.equals(current)) {
            return new Acquisition(Status.ALREADY_DONE, eventId, null);
        }
        if (current != null) {
            return new Acquisition(Status.IN_PROGRESS, eventId, null);
        }

        String token = PROCESSING_PREFIX + UUID.randomUUID();
        redisTemplate.opsForValue().set(key, token);                     // ②
        hook.at(Point.ACQUIRE_AFTER_SET);

        redisTemplate.expire(key, processingTtl);                        // ③
        return new Acquisition(Status.ACQUIRED, eventId, token);
    }

    /** GET으로 내 토큰인지 확인 → SET DONE. 사이에 소유권이 바뀔 수 있다. */
    public boolean markDone(Acquisition acquisition) {
        String key = key(acquisition.eventId());

        String current = redisTemplate.opsForValue().get(key);
        hook.at(Point.MARK_DONE_AFTER_CHECK);

        if (!acquisition.token().equals(current)) {
            return false;
        }
        redisTemplate.opsForValue().set(key, DONE, doneTtl);
        return true;
    }

    /** GET으로 내 토큰인지 확인 → DEL. 사이에 소유권이 바뀌면 남의 키를 지운다. (경쟁 조건 3) */
    public void release(Acquisition acquisition) {
        String key = key(acquisition.eventId());

        String current = redisTemplate.opsForValue().get(key);
        hook.at(Point.RELEASE_AFTER_CHECK);

        if (acquisition.token().equals(current)) {
            redisTemplate.delete(key);
        }
    }

    public static String key(String eventId) {
        return KEY_PREFIX + eventId;
    }

    public enum Point {
        ACQUIRE_AFTER_CHECK,
        ACQUIRE_AFTER_SET,
        MARK_DONE_AFTER_CHECK,
        RELEASE_AFTER_CHECK
    }

    @FunctionalInterface
    public interface RaceHook {
        void at(Point point);
    }
}