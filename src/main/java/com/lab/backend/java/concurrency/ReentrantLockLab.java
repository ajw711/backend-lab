package com.lab.backend.java.concurrency;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class ReentrantLockLab {

    public static void main(String[] args) {
        //verifyReentrantLock();
        //verifyTryLock();
        //verifyTryLockTimeout();
        compareSynchronizedAndReentrantLock();
    }

    private static final ReentrantLock lock = new ReentrantLock();
    private static int syncCounter = 0;

    static void incrementWithLock() {
        lock.lock();

        try {
            syncCounter++;
        } finally {
            lock.unlock();
        }
    }

    /*
     * ReentrantLock을 사용해 공유 변수 증가 구간을 보호한다.
     *
     * lock.lock()
     * - 락을 획득할 때까지 대기한다.
     *
     * try/finally
     * - 임계영역 실행 중 예외가 발생해도
     *   finally에서 반드시 unlock()이 실행되도록 한다.
     *
     * unlock() 누락 시 다른 스레드가 계속 락을 획득하지 못해
     * 교착/무한 대기 문제가 생길 수 있다.
     *
     * synchronized와 달리 ReentrantLock은
     * tryLock(), timeout, interruptible lock 등
     * 락 획득 방식을 더 세밀하게 제어할 수 있다.
     */
    static void verifyReentrantLock() {
        syncCounter = 0;

        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementWithLock();
            }
        });

        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementWithLock();
            }
        });

        Thread thread3 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementWithLock();
            }
        });

        thread1.start();
        thread2.start();
        thread3.start();

        try {
            thread1.join();
            thread2.join();
            thread3.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println("expected: 300000");
        System.out.println("actual  : " + syncCounter);
    }

    /*
     * tryLock()은 lock을 즉시 획득할 수 있는지 확인한다.
     *
     * 획득 성공:
     * - true 반환
     * - 작업 후 반드시 unlock()
     *
     * 획득 실패:
     * - false 반환
     * - lock이 풀릴 때까지 기다리지 않는다.
     *
     * lock()과 달리 무한 대기를 피하고
     * 실패 시 다른 로직을 수행할 수 있다.
     */
    static void verifyTryLock() {
        Thread thread1 = new Thread(() -> {
            lock.lock();
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            } finally {
                lock.unlock();
            }
        });

        Thread thread2 = new Thread(() -> {
            boolean acquired = lock.tryLock();

            if (acquired) {
                try {
                    System.out.println("thread2: lock 획득 성공");
                } finally {
                    lock.unlock();
                }
            } else {
                System.out.println("thread2: lock 획득 실패");
            }
        });

        thread1.start();
        thread2.start();

        try {
            thread1.join();
            thread2.join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    /*
     * tryLock(timeout, unit)은 지정한 시간 동안만 lock 획득을 기다린다.
     *
     * 현재 실습:
     * - thread1은 lock을 획득한 뒤 2초 동안 유지
     * - thread2는 tryLock(500ms)로 최대 500ms만 대기
     *
     * thread1이 500ms 안에 lock을 해제하지 않으므로
     * thread2는 false를 반환하고 "lock 획득 실패" 분기로 들어간다.
     *
     * 이 실패는 예외나 오류가 아니라
     * "지정한 시간 안에 lock을 얻지 못했다"는 정상적인 결과다.
     *
     * lock()과 달리 무한정 기다리지 않고
     * timeout 이후 다른 처리로 전환할 수 있다는 장점이 있다.
     */
    static void verifyTryLockTimeout() {
        Thread thread1 = new Thread(() -> {
            lock.lock();
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            } finally {
                lock.unlock();
            }
        });

        Thread thread2 = new Thread(() -> {

            try {
                boolean acquired = lock.tryLock(500, TimeUnit.MILLISECONDS);
                if (acquired) {
                    try {
                        System.out.println("thread2: lock success");
                    } finally {
                        lock.unlock();
                    }
                } else {
                    System.out.println("thread2: lock fail");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        thread1.start();
        thread2.start();

        try {
            thread1.join();
            thread2.join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }

    private static int synchronizedCounter = 0;
    private static int reentrantCounter = 0;

    private static synchronized void incrementSynchronized() {
        synchronizedCounter++;
    }

    private static void incrementReentrantLock() {
        lock.lock();

        try {
            reentrantCounter++;
        } finally {
            lock.unlock();
        }
    }

    /*
     * synchronized vs ReentrantLock
     *
     * 결과:
     * expected          : 3000000
     * synchronized      : 3000000
     * reentrantLock     : 3000000
     *
     * synchronized time : 131 ms
     * reentrant time    : 70 ms
     *
     * 둘 다 동일한 공유 상태를 안전하게 보호했고
     * 정확한 결과가 나왔다.
     *
     * 이번 실험에서는 ReentrantLock이 더 빠르게 측정됐지만
     * 항상 ReentrantLock이 synchronized보다 빠른 것은 아니다.
     *
     * synchronized
     * - 문법이 단순함
     * - 블록을 벗어나면 lock이 자동 해제됨
     * - 기본적인 상호배제에 적합
     *
     * ReentrantLock
     * - lock/unlock을 직접 관리
     * - tryLock 가능
     * - timeout 가능
     * - interruptible lock 가능
     * - 락 획득 정책을 더 세밀하게 제어할 수 있음
     *
     * 실무에서는 단순 성능 차이보다
     * tryLock/timeout 등의 제어 기능이 필요한지를 기준으로 선택한다.
     */
    static void compareSynchronizedAndReentrantLock() {
        int threadCount = 3;
        int repeat = 1_000_000;
        int expected = threadCount * repeat;

        synchronizedCounter = 0;
        reentrantCounter = 0;

        long synchronizedTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = new Thread(() -> {
                    for (int j = 0; j < repeat; j++) {
                        incrementSynchronized();
                    }
                });
            }

            for (Thread thread : threads) {
                thread.start();
            }

            for (Thread thread : threads) {
                try {
                    thread.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
            }
        });

        long reentrantLockTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = new Thread(() -> {
                    for (int j = 0; j < repeat; j++) {
                        incrementReentrantLock();
                    }
                });
            }

            for (Thread thread : threads) {
                thread.start();
            }

            for (Thread thread : threads) {
                try {
                    thread.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
            }
        });

        System.out.println("=== synchronized vs ReentrantLock ===");
        System.out.println("expected          : " + expected);
        System.out.println("synchronized      : " + synchronizedCounter);
        System.out.println("reentrantLock     : " + reentrantCounter);
        System.out.println("synchronized time : " + synchronizedTime + " ms");
        System.out.println("reentrant time    : " + reentrantLockTime + " ms");
    }
}
