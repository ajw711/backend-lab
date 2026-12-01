package com.lab.backend.java.virtualthread;

import java.util.concurrent.*;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class VirtualThreadLab {

    public static void main(String[] args) throws InterruptedException {
        //comparePlatformAndVirtualThreads();
        //compareBlockingTasks();
        //compareCpuBoundTasks();
        //verifyDbConnectionPoolLimit();
        //verifyVirtualThreadLocal();
        verifyThreadLocalMemoryCost();
    }

    /*
     * threadCount = 10,000
     *
     * 결과:
     * platform thread : 1226 ms
     * virtual thread  : 141 ms
     *
     * 동시 작업 수가 증가하자 차이가 크게 벌어졌다.
     *
     * Platform Thread
     * - 많은 OS thread 생성/스케줄링 비용이 발생
     * - thread 수가 커질수록 메모리와 스케줄링 부담이 증가
     *
     * Virtual Thread
     * - JVM이 가볍게 관리
     * - blocking 작업에서 carrier thread를 효율적으로 활용
     * - 수천~수만 개의 동시 대기 작업에 유리
     *
     * 핵심:
     * Virtual Thread는 "연산 자체를 빠르게" 만드는 것이 아니라
     * 많은 blocking 작업을 저비용으로 동시에 유지하는 데 강하다.
     */
    static void comparePlatformAndVirtualThreads() {
        int threadCount = 1000;

        long platformThreadTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = new Thread(() -> {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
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

        long virtualThreadTime = measure(() -> {
            Thread[] threads = new Thread[threadCount];

            for (int i = 0; i < threadCount; i++) {
                threads[i] = Thread.ofVirtual()
                        .unstarted(() -> {
                            try {
                                Thread.sleep(100);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new RuntimeException(e);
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

        System.out.println("=== Platform Thread vs Virtual Thread ===");
        System.out.println("platform thread : " + platformThreadTime + " ms");
        System.out.println("virtual thread  : " + virtualThreadTime + " ms");
    }

    /*
     * Blocking 작업 비교
     *
     * 결과:
     * platform pool   : 2028 ms
     * virtual threads : 121 ms
     *
     * Platform Thread Pool
     * - fixedThreadPool(50)을 사용
     * - 동시에 최대 50개 작업만 실행
     * - 1000개 작업은 약 20번에 나눠 처리
     * - 각 작업이 100ms blocking이므로 약 2초 소요
     *
     * Virtual Thread
     * - 작업마다 virtual thread 생성
     * - blocking 중 carrier thread를 오래 점유하지 않음
     * - 많은 blocking 작업을 동시에 유지하기에 유리
     *
     * 핵심:
     * Virtual Thread는 CPU 연산 자체를 빠르게 만드는 것이 아니라
     * blocking 때문에 platform thread가 묶이는 비용을 줄이는 데 강하다.
     */
    static void compareBlockingTasks() {
        int taskCount = 1_000;

        long platformThreadTime = measure(() -> {
            ExecutorService executor = Executors.newFixedThreadPool(50);

            for (int i = 0; i < taskCount; i++) {
                executor.submit(() -> {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            executor.shutdown();

            try {
                executor.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        long virtualThreadTime = measure(() -> {
            ExecutorService executor =
                    Executors.newVirtualThreadPerTaskExecutor();

            for (int i = 0; i < taskCount; i++) {
                executor.submit(() -> {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            executor.shutdown();

            try {
                executor.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        System.out.println("=== Blocking Tasks ===");
        System.out.println("platform pool  : " + platformThreadTime + " ms");
        System.out.println("virtual threads: " + virtualThreadTime + " ms");
    }

    private static long cpuWork(int n) {
        long result = n;

        for (int i = 0; i < 100_000; i++) {
            result = result * 31 + i;
        }

        return result;
    }

    /*
     * CPU-bound 작업 비교
     *
     * 결과:
     * platform pool  : 6397 ms
     * virtual thread : 74283 ms
     *
     * CPU-bound 작업은 blocking 없이 계속 CPU를 사용한다.
     *
     * Platform Thread Pool
     * - CPU 코어 수 정도로 thread 수를 제한
     * - 동시에 실행되는 CPU 작업 수를 제어
     * - 과도한 context switching을 줄일 수 있음
     *
     * Virtual Thread
     * - 많은 virtual thread를 생성하는 것은 저렴하지만
     *   실제 CPU 코어 수가 증가하는 것은 아님
     * - 많은 CPU-bound 작업이 동시에 실행되려고 하면
     *   제한된 CPU 자원을 놓고 경쟁하게 됨
     * - scheduling/context switching overhead가 증가할 수 있음
     *
     * 핵심:
     * Virtual Thread는 많은 blocking 작업에 적합하다.
     * CPU-bound 작업에서는 thread 수를 CPU 코어 수에 맞게
     * 제한하는 방식이 더 적합할 수 있다.
     */
    static void compareCpuBoundTasks() {
        int taskCount = 10_000_000;

        long platformTime = measure(() -> {
            ExecutorService executor =
                    Executors.newFixedThreadPool(
                            Runtime.getRuntime().availableProcessors()
                    );

            for (int i = 0; i < taskCount; i++) {
                int value = i;

                executor.submit(() -> {
                    cpuWork(value);
                });
            }

            executor.shutdown();

            try {
                executor.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        long virtualTime = measure(() -> {
            ExecutorService executor =
                    Executors.newVirtualThreadPerTaskExecutor();

            for (int i = 0; i < taskCount; i++) {
                int value = i;

                executor.submit(() -> {
                    cpuWork(value);
                });
            }

            executor.shutdown();

            try {
                executor.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        System.out.println("platform pool : " + platformTime + " ms");
        System.out.println("virtual thread: " + virtualTime + " ms");
    }

    /*
     * Virtual Thread + DB Connection Pool 제한
     *
     * 결과:
     * virtual thread + db pool : 5063 ms
     *
     * Virtual Thread는 1,000개 생성했지만
     * Semaphore로 DB Connection Pool을 20개로 제한했다.
     *
     * 따라서 동시에 DB 작업을 수행할 수 있는 작업은 최대 20개다.
     *
     * 1000 / 20 = 50 batch
     * 50 * 100ms = 약 5000ms
     *
     * 핵심:
     * Virtual Thread는 많은 blocking 작업을 저비용으로 대기시킬 수 있지만,
     * DB Connection Pool 같은 외부 자원의 동시 처리 한계까지 없애주지는 않는다.
     *
     * 즉 병목이 Thread에서 DB Connection Pool로 이동할 수 있다.
     */
    static void verifyDbConnectionPoolLimit() {
        int taskCount = 1_000;
        int connectionPoolSize = 20;

        Semaphore connectionPool = new Semaphore(connectionPoolSize);

        long time = measure(() -> {
            ExecutorService executor =
                    Executors.newVirtualThreadPerTaskExecutor();

            for (int i = 0; i < taskCount; i++) {
                executor.submit(() -> {
                    try {
                        connectionPool.acquire();

                        try {
                            Thread.sleep(100);
                        } finally {
                            connectionPool.release();
                        }

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            executor.shutdown();

            try {
                executor.awaitTermination(1, TimeUnit.MINUTES);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        });

        System.out.println("virtual thread + db pool : " + time + " ms");
    }

    private static final ThreadLocal<String> context = new ThreadLocal<>();

    /*
     * Virtual Thread + ThreadLocal
     *
     * 각 Virtual Thread에서 서로 다른 값을 ThreadLocal에 저장하고 조회했다.
     *
     * 결과:
     * expected 값과 actual 값이 모두 일치했다.
     *
     * 따라서 Virtual Thread도 Platform Thread와 마찬가지로
     * 각 Thread마다 독립적인 ThreadLocal 값을 가진다.
     *
     * 주의:
     * Virtual Thread를 매우 많이 생성하는 환경에서
     * ThreadLocal에 큰 객체를 저장하면 Thread 수만큼 메모리 사용량이 증가할 수 있다.
     *
     * 사용 후 remove()를 호출하여 불필요한 참조가 남지 않도록 하는 것이 좋다.
     */
    static void verifyVirtualThreadLocal() throws InterruptedException {
        ExecutorService executor =
                Executors.newVirtualThreadPerTaskExecutor();

        for (int i = 0; i < 10; i++) {
            int id = i;

            executor.submit(() -> {
                context.set("request-" + id);

                System.out.println(
                        "expected=request-" + id +
                                ", actual=" + context.get() +
                                ", thread=" + Thread.currentThread()
                );

                context.remove();
            });
        }

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);
    }

    /*
     * Virtual Thread + ThreadLocal 메모리 비용
     *
     * 결과:
     * before                  : 3 MB
     * while holding ThreadLocal: 108 MB
     * after remove + GC        : 2 MB
     *
     * 1,000개의 Virtual Thread가 각각 약 100KB 객체를
     * ThreadLocal에 보관하면서 Heap 사용량이 약 100MB 증가했다.
     *
     * Virtual Thread 자체는 가볍지만,
     * 각 Virtual Thread의 ThreadLocal에 큰 객체를 저장하면
     * Thread 수에 비례하여 메모리 사용량이 증가할 수 있다.
     *
     * remove()로 참조를 제거한 뒤 GC가 수행되면서
     * 사용 메모리가 다시 감소했다.
     *
     * 핵심:
     * Virtual Thread를 많이 사용할수록
     * ThreadLocal에 저장하는 값의 크기와 수명도 중요하다.
     */
    static void verifyThreadLocalMemoryCost() throws InterruptedException {
        int taskCount = 1_000;

        ThreadLocal<byte[]> local = new ThreadLocal<>();
        CountDownLatch ready = new CountDownLatch(taskCount);
        CountDownLatch release = new CountDownLatch(1);

        Runtime runtime = Runtime.getRuntime();

        System.out.println("before: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");

        ExecutorService executor =
                Executors.newVirtualThreadPerTaskExecutor();

        for (int i = 0; i < taskCount; i++) {
            executor.submit(() -> {
                local.set(new byte[100 * 1024]); // 100KB

                ready.countDown();

                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                } finally {
                    local.remove();
                }
            });
        }

        // 1000개 모두 ThreadLocal 값을 넣을 때까지 기다림
        ready.await();

        System.out.println("while holding ThreadLocal: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");

        // 이제 작업 종료 허용
        release.countDown();

        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        System.gc();

        Thread.sleep(1000);

        System.out.println("after remove + GC: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");
    }
}
