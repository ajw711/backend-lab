package com.lab.backend.java.concurrency;

import java.util.concurrent.atomic.AtomicInteger;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class RaceConditionLab {

    private static int counter = 0;

    public static void main(String[] args) {
        //verifyRaceCondition();
        //verifySynchronized();
        //verifySynchronizedBlock();
        //verifyAtomicInteger();
        //verifyCompareAndSet();
        compareSynchronizedAndAtomic();
    }

    /*
     * 여러 스레드가 같은 counter를 동시에 증가시키면 race condition이 발생한다.
     *
     * counter++는 하나의 원자적 연산이 아니다.
     *
     * 실제로는 대략:
     * 1. counter 값을 읽음
     * 2. 1 증가
     * 3. 결과를 다시 저장
     *
     * 여러 스레드가 같은 값을 동시에 읽으면
     * 서로의 증가 결과를 덮어쓰면서 lost update가 발생한다.
     *
     * 결과:
     * expected: 300000
     * actual  : 137873
     */
    static void verifyRaceCondition() {
        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter++;
            }
        });
        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter++;
            }
        });
        Thread thread3 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter++;
            }
        });
        thread1.start();
        thread2.start();
        thread3.start();
        // 여러 Thread 생성
        // 각 Thread가 counter++ 반복
        // 전부 끝날 때까지 기다림
        // expected / actual 출력
        try {
            thread1.join();
            thread2.join();
            thread3.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println("expected: 300000");
        System.out.println("actual  : " + counter);
    }

    static synchronized void increment() {
        counter++;
    }

    /*
     * synchronized method 방식
     *
     * 여러 스레드가 동시에 counter++를 수행하면 race condition이 발생하지만,
     * synchronized를 메서드에 적용하면 한 번에 하나의 스레드만
     * increment()에 진입할 수 있다.
     *
     * counter++의 read -> modify -> write 과정이 다른 스레드와 겹치지 않기 때문에
     * lost update가 발생하지 않고 기대값 300000이 정확히 나온다.
     *
     * 단점:
     * - 메서드 전체가 임계영역이 된다.
     * - 락 경쟁이 심하면 처리량이 떨어질 수 있다.
     */
    static void verifySynchronized() {
        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                increment();
            }
        });
        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                increment();
            }
        });
        Thread thread3 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                increment();
            }
        });
        thread1.start();
        thread2.start();
        thread3.start();
        // 여러 Thread 생성
        // 각 Thread가 counter++ 반복
        // 전부 끝날 때까지 기다림
        // expected / actual 출력
        try {
            thread1.join();
            thread2.join();
            thread3.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println("expected: 300000");
        System.out.println("actual  : " + counter);
    }

    private static final Object lock = new Object();
    static void incrementBlock() {
        synchronized (lock) {
            counter++;
        }
    }
    /*
     * synchronized block 방식
     *
     * 메서드 전체를 잠그지 않고,
     * 실제로 공유 상태를 변경하는 counter++ 구간만 lock으로 보호한다.
     *
     * 모든 스레드가 같은 lock 객체를 사용하기 때문에
     * 한 번에 하나의 스레드만 synchronized block에 진입할 수 있다.
     *
     * 결과:
     * expected: 300000
     * actual  : 300000
     *
     * synchronized method와 동일하게 race condition을 막을 수 있지만,
     * 필요한 구간만 임계영역으로 지정할 수 있어서
     * 락 범위를 더 작게 유지할 수 있다.
     *
     * 실무에서는 가능하면 락 범위를 최소화해서
     * 불필요한 대기와 처리량 저하를 줄이는 것이 중요하다.
     */
    static void verifySynchronizedBlock() {
        counter = 0;
        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementBlock();
            }
        });
        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementBlock();
            }
        });
        Thread thread3 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                incrementBlock();
            }
        });
        thread1.start();
        thread2.start();
        thread3.start();
        // 여러 Thread 생성
        // 각 Thread가 counter++ 반복
        // 전부 끝날 때까지 기다림
        // expected / actual 출력
        try {
            thread1.join();
            thread2.join();
            thread3.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println("expected: 300000");
        System.out.println("actual  : " + counter);
    }

    /*
     * AtomicInteger는 synchronized 없이도 원자적인 증가 연산을 제공한다.
     *
     * incrementAndGet() 내부에서는 CAS(Compare-And-Set) 방식으로
     * 현재 값이 예상한 값과 같은지 확인한 뒤 갱신한다.
     *
     * 다른 스레드가 먼저 값을 변경해서 CAS가 실패하면
     * 최신 값을 다시 읽고 재시도한다.
     *
     * 따라서 counter++처럼 lost update가 발생하지 않는다.
     *
     * 결과:
     * expected: 300000
     * actual  : 300000
     *
     * 실무:
     * - 단순한 카운터 증가/감소처럼 짧은 원자 연산에는 Atomic 계열이 적합하다.
     * - 여러 상태를 한꺼번에 보호해야 하는 복잡한 임계영역에는
     *   synchronized나 Lock이 더 적합할 수 있다.
     */
    static void verifyAtomicInteger() {
        AtomicInteger counter = new AtomicInteger(0);
        Thread thread1 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter.incrementAndGet();
            }
        });
        Thread thread2 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter.incrementAndGet();
            }
        });
        Thread thread3 = new Thread(() -> {
            for (int i = 0; i < 100_000; i++) {
                counter.incrementAndGet();
            }
        });
        thread1.start();
        thread2.start();
        thread3.start();
        // 여러 Thread 생성
        // 각 Thread가 counter++ 반복
        // 전부 끝날 때까지 기다림
        // expected / actual 출력
        try {
            thread1.join();
            thread2.join();
            thread3.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println("expected: 300000");
        System.out.println("actual  : " + counter.get());
    }

    /*
     * CAS(Compare-And-Set) 동작 확인
     *
     * 현재 값이 expected와 같을 때만 update 값으로 변경한다.
     *
     * 첫 번째 실행:
     * value = 10
     * compareAndSet(10, 20)
     *
     * 현재 값과 expected가 같으므로 변경 성공
     * firstResult = true
     * value = 20
     *
     * 두 번째 실행:
     * 현재 value는 이미 20
     * compareAndSet(10, 30)
     *
     * 현재 값(20)과 expected(10)가 다르므로 변경 실패
     * secondResult = false
     * value는 그대로 20
     *
     * CAS는 "내가 예상한 값이 아직 그대로인지 확인한 뒤 변경"하는 방식이다.
     * 다른 스레드가 먼저 값을 바꿨다면 CAS는 실패하고,
     * AtomicInteger 같은 클래스는 보통 최신 값을 다시 읽어 재시도한다.
     */
    static void verifyCompareAndSet() {
        AtomicInteger value = new AtomicInteger(10);

        // 1. 현재 값이 10이면 20으로 변경
        boolean firstResult = value.compareAndSet(10, 20);

        System.out.println("firstResult: " + firstResult);
        System.out.println("value: " + value.get());

        // 2. 현재 값이 10이면 30으로 변경
        boolean secondResult = value.compareAndSet(10,30);

        System.out.println("secondResult: " + secondResult);
        System.out.println("value: " + value.get());
    }

    private static int syncCounter = 0;

    private static synchronized void syncIncrement() {
        syncCounter++;
    }

    /*
     * synchronized vs AtomicInteger 성능 비교
     *
     * 결과:
     * expected            : 3000000
     * synchronized result : 3000000
     * atomic result       : 3000000
     *
     * synchronized time   : 220 ms
     * AtomicInteger time  : 37 ms
     *
     * 둘 다 동시성 안전성을 보장해 정확한 결과가 나왔다.
     *
     * synchronized
     * - lock을 획득한 하나의 스레드만 임계영역에 진입
     * - 다른 스레드는 lock을 기다림
     *
     * AtomicInteger
     * - CAS를 이용해 원자적으로 값을 변경
     * - CAS 실패 시 최신 값을 기준으로 다시 시도
     * - 단순 증가처럼 짧은 연산에서는 lock 방식보다 유리할 수 있음
     *
     * 단, AtomicInteger가 항상 synchronized보다 빠른 것은 아니다.
     * 경쟁이 매우 심하면 CAS 재시도가 많아질 수 있다.
     *
     * 실무:
     * - 단순 카운터/단일 값 갱신 -> Atomic 계열 고려
     * - 여러 값이나 여러 연산을 하나의 임계영역으로 보호해야 함
     *   -> synchronized / Lock 고려
     */
    static void compareSynchronizedAndAtomic() {
        int threadCount = 3;
        int repeat = 1_000_000;
        int expected = threadCount * repeat;

        syncCounter = 0;
        // synchronized 방식 시간 측정
        long synchronizedTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = new Thread(() -> {
                    for (int j = 0; j < repeat; j++) {
                        syncIncrement();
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
        // AtomicInteger 방식 시간 측정
        AtomicInteger atomicCounter = new AtomicInteger(0);
        long atomicTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = new Thread(() -> {
                    for (int j = 0; j < repeat; j++) {
                        atomicCounter.incrementAndGet();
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
        // expected / actual 출력
        // 수행 시간 출력
        System.out.println("=== synchronized vs AtomicInteger ===");

        System.out.println("expected            : " + expected);
        System.out.println("synchronized result : " + syncCounter);
        System.out.println("atomic result       : " + atomicCounter.get());

        System.out.println("synchronized time   : " + synchronizedTime + " ms");
        System.out.println("atomic time         : " + atomicTime + " ms");
    }
}
