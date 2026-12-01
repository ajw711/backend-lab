package com.lab.backend.redis.stream.idempotency;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * eventId 단위로 "처리 중 / 처리 완료" 상태를 Redis에 기록해 중복 처리를 막는다.
 *
 * 키: idempotency:order-event:{eventId}
 *   - 없음                → 처음 들어온 이벤트
 *   - PROCESSING:{토큰}   → 처리 중 (짧은 TTL, 워커가 죽으면 자동 해제)
 *   - DONE                → 처리 완료 (긴 TTL)
 */
@Component
public class RedisIdempotencyGuard {

    static final String KEY_PREFIX = "idempotency:order-event:";
    static final String DONE = "DONE";
    public static final String PROCESSING_PREFIX = "PROCESSING:";

    /** 내 토큰일 때만 DONE으로 바꾼다. */
    private static final RedisScript<Long> MARK_DONE = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
                    "  redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3]) " +
                    "  return 1 " +
                    "end " +
                    "return 0",
            Long.class);

    /** 내 토큰일 때만 삭제한다. (처리 실패 시 재시도 허용) */
    private static final RedisScript<Long> RELEASE = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
                    "  return redis.call('DEL', KEYS[1]) " +
                    "end " +
                    "return 0",
            Long.class);

    private final StringRedisTemplate redisTemplate;
    private final Duration processingTtl;
    private final Duration doneTtl;

    public RedisIdempotencyGuard(
            StringRedisTemplate redisTemplate,
            @Value("${redis.stream.idempotency.processing-ttl:30s}") Duration processingTtl,
            @Value("${redis.stream.idempotency.done-ttl:7d}") Duration doneTtl
    ) {
        this.redisTemplate = redisTemplate;
        this.processingTtl = processingTtl;
        this.doneTtl = doneTtl;
    }

    public Acquisition tryAcquire(String eventId) {
        String key = key(eventId);
        String token = PROCESSING_PREFIX + UUID.randomUUID();

        // SET key token NX PX processingTtl
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, processingTtl);
        if (Boolean.TRUE.equals(acquired)) {
            return new Acquisition(Status.ACQUIRED, eventId, token);
        }

        String current = redisTemplate.opsForValue().get(key);
        if (DONE.equals(current)) {
            return new Acquisition(Status.ALREADY_DONE, eventId, null);
        }

        // 다른 워커가 처리 중이거나, 조회 직전에 TTL이 끝난 경우 → 다음 기회에 재시도
        return new Acquisition(Status.IN_PROGRESS, eventId, null);
    }

    /** @return false면 처리 중 TTL이 지나 소유권을 잃은 것 */
    public boolean markDone(Acquisition acquisition) {
        Long result = redisTemplate.execute(
                MARK_DONE,
                List.of(key(acquisition.eventId())),
                acquisition.token(), DONE, String.valueOf(doneTtl.toMillis()));
        return result != null && result == 1L;
    }

    public void release(Acquisition acquisition) {
        redisTemplate.execute(RELEASE, List.of(key(acquisition.eventId())), acquisition.token());
    }

    public static String key(String eventId) {
        return KEY_PREFIX + eventId;
    }

    public enum Status { ACQUIRED, ALREADY_DONE, IN_PROGRESS }

    public record Acquisition(Status status, String eventId, String token) { }
}