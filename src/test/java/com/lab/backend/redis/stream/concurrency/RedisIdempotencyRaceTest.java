package com.lab.backend.redis.stream.concurrency;

import com.lab.backend.redis.stream.concurrency.NaiveIdempotencyGuard.Point;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Acquisition;
import com.lab.backend.redis.stream.idempotency.RedisIdempotencyGuard.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataRedisTest(properties = "spring.data.redis.port=6380")
class RedisIdempotencyRaceTest {

    private static final String EVENT_ID = "race-event-1";
    private static final String KEY = NaiveIdempotencyGuard.key(EVENT_ID);
    private static final String WORKER_B_TOKEN = NaiveIdempotencyGuard.PROCESSING_PREFIX + "worker-B";

    private static final Duration PROCESSING_TTL = Duration.ofSeconds(30);
    private static final Duration DONE_TTL = Duration.ofHours(1);
    private static final int THREADS = 20;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private NaiveIdempotencyGuard naive;
    private RedisIdempotencyGuard atomic;
    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        redisTemplate.delete(KEY);
        naive = new NaiveIdempotencyGuard(redisTemplate, PROCESSING_TTL, DONE_TTL);
        atomic = new RedisIdempotencyGuard(redisTemplate, PROCESSING_TTL, DONE_TTL);
        executor = Executors.newFixedThreadPool(THREADS);
    }

    @AfterEach
    void tearDown() {
        executor.shutdownNow();
    }

    // ─────────────────────────────────────────────
    // 경쟁 조건 1: 확인(GET)과 기록(SET)이 분리됨
    // ─────────────────────────────────────────────

    @Test
    void 이전_확인과_기록이_분리되면_두_워커가_동시에_처리권을_얻는다() throws Exception {
        // 두 워커 모두 GET("없음")을 마칠 때까지 SET으로 못 넘어가게 붙잡는다.
        CyclicBarrier bothChecked = new CyclicBarrier(2);
        naive.setHook(point -> {
            if (point == Point.ACQUIRE_AFTER_CHECK) {
                await(bothChecked);
            }
        });

        List<Acquisition> results = runConcurrently(2, () -> naive.tryAcquire(EVENT_ID));

        // 둘 다 ACQUIRED → 같은 이벤트를 두 워커가 동시에 처리
        assertThat(results).extracting(Acquisition::status)
                .containsExactly(Status.ACQUIRED, Status.ACQUIRED);
    }

    @Test
    void 이후_SET_NX는_동시에_요청해도_한_워커만_처리권을_얻는다() throws Exception {
        List<Acquisition> results = runConcurrently(THREADS, () -> atomic.tryAcquire(EVENT_ID));

        assertThat(results).filteredOn(a -> a.status() == Status.ACQUIRED).hasSize(1);
        assertThat(results).filteredOn(a -> a.status() == Status.IN_PROGRESS).hasSize(THREADS - 1);
    }

    // ─────────────────────────────────────────────
    // 경쟁 조건 2: 기록(SET)과 만료 설정(EXPIRE)이 분리됨
    // ─────────────────────────────────────────────

    @Test
    void 이전_기록과_TTL_설정이_분리되면_중간에_죽을_때_키가_영원히_남는다() {
        // SET 직후, EXPIRE 전에 워커가 죽은 상황
        naive.setHook(point -> {
            if (point == Point.ACQUIRE_AFTER_SET) {
                throw new SimulatedCrash();
            }
        });

        assertThatThrownBy(() -> naive.tryAcquire(EVENT_ID)).isInstanceOf(SimulatedCrash.class);

        // TTL -1 = 만료 없음
        assertThat(redisTemplate.getExpire(KEY)).isEqualTo(-1L);

        // 이후 어떤 워커가 와도 "처리 중"으로 보여 영원히 처리되지 않는다.
        naive.setHook(point -> { });
        assertThat(naive.tryAcquire(EVENT_ID).status()).isEqualTo(Status.IN_PROGRESS);
    }

    @Test
    void 이후_SET_NX_PX는_기록과_TTL이_한_번에_설정된다() {
        atomic.tryAcquire(EVENT_ID);

        assertThat(redisTemplate.getExpire(KEY))
                .isPositive()
                .isLessThanOrEqualTo(PROCESSING_TTL.toSeconds());
    }

    // ─────────────────────────────────────────────
    // 경쟁 조건 3: 소유권 확인(GET)과 삭제(DEL)가 분리됨
    // ─────────────────────────────────────────────

    @Test
    void 이전_확인과_삭제가_분리되면_다른_워커의_처리권을_지운다() {
        Acquisition workerA = naive.tryAcquire(EVENT_ID);

        // A가 "내 토큰 맞음"을 확인한 직후, A의 TTL이 끝나고 B가 처리권을 얻은 상황
        naive.setHook(point -> {
            if (point == Point.RELEASE_AFTER_CHECK) {
                redisTemplate.opsForValue().set(KEY, WORKER_B_TOKEN, PROCESSING_TTL);
            }
        });

        naive.release(workerA); // A는 이미 확인을 마쳤으므로 B의 키를 지운다.
        naive.setHook(point -> { });

        // B가 처리 중인데 키가 사라짐 → C가 처리권을 얻음 → B, C 동시 처리
        assertThat(redisTemplate.hasKey(KEY)).isFalse();
        assertThat(naive.tryAcquire(EVENT_ID).status()).isEqualTo(Status.ACQUIRED);
    }

    @Test
    void 이후_Lua_스크립트는_내_토큰일_때만_삭제한다() {
        Acquisition workerA = atomic.tryAcquire(EVENT_ID);

        // Lua 실행 중에는 아무도 끼어들 수 없다.
        // 그래서 같은 상황은 "release 호출 전에 B가 이미 가져간 경우"로만 만들 수 있다.
        redisTemplate.opsForValue().set(KEY, WORKER_B_TOKEN, PROCESSING_TTL);

        atomic.release(workerA);

        assertThat(redisTemplate.opsForValue().get(KEY)).isEqualTo(WORKER_B_TOKEN);
        assertThat(atomic.tryAcquire(EVENT_ID).status()).isEqualTo(Status.IN_PROGRESS);
    }

    // ─────────────────────────────────────────────
    // 원자적으로 만들어도 남는 문제: 처리 시간 > TTL
    // ─────────────────────────────────────────────

    @Test
    void 한계_처리가_TTL보다_오래_걸리면_원자적이어도_두_워커가_동시에_처리한다() throws InterruptedException {
        RedisIdempotencyGuard shortLease =
                new RedisIdempotencyGuard(redisTemplate, Duration.ofSeconds(1), DONE_TTL);

        Acquisition workerA = shortLease.tryAcquire(EVENT_ID);
        Thread.sleep(1_200); // A가 아직 처리 중인데 TTL이 끝남

        Acquisition workerB = shortLease.tryAcquire(EVENT_ID);

        assertThat(workerA.status()).isEqualTo(Status.ACQUIRED);
        assertThat(workerB.status()).isEqualTo(Status.ACQUIRED);

        // A는 뒤늦게 끝나도 DONE을 기록하지 못한다. (Lua가 막음) → 경고 로그 대상
        assertThat(shortLease.markDone(workerA)).isFalse();
        assertThat(shortLease.markDone(workerB)).isTrue();
    }

    // ─────────────────────────────────────────────

    /** 모든 스레드를 준비시킨 뒤 동시에 출발시킨다. */
    private <T> List<T> runConcurrently(int threads, Callable<T> task) throws Exception {
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                return task.call();
            }));
        }

        ready.await();
        start.countDown();

        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get(5, TimeUnit.SECONDS));
        }
        return results;
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static class SimulatedCrash extends RuntimeException { }
}