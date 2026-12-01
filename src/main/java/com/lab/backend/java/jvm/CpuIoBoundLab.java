package com.lab.backend.java.jvm;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class CpuIoBoundLab {

    static void main(String[] args) {
        //compareCpuBoundThreadCount();
        compareIoBoundThreadCount();
    }

    /*
     * CPU-bound 작업에서 Thread 수 증가에 따른 성능 비교
     *
     * 결과:
     * thread=1  : 352 ms
     * thread=2  : 180 ms
     * thread=4  : 94 ms
     * thread=8  : 55 ms
     * thread=16 : 38 ms
     * thread=32 : 35 ms
     * thread=64 : 40 ms
     *
     * Thread 수를 늘리면서 여러 CPU 코어를 활용할 수 있어
     * 일정 구간까지 처리 시간이 감소했다.
     *
     * 하지만 Thread 수를 계속 늘려도 CPU 코어 수 자체가
     * 증가하는 것은 아니기 때문에 성능 향상은 한계가 있다.
     *
     * 이번 결과에서는 16~32 Thread 부근부터 개선폭이 매우 작아졌고,
     * 64 Thread에서는 오히려 처리 시간이 증가했다.
     *
     * CPU-bound 작업에서 과도한 Thread 수는
     * scheduling / context switching 비용을 증가시킬 수 있다.
     *
     * 핵심:
     * CPU-bound 작업은 Thread를 무작정 많이 만드는 것보다
     * CPU 코어 수를 고려해 적절한 병렬도를 설정하는 것이 중요하다.
     */
    static void compareCpuBoundThreadCount() {
        int taskCount = 100;

        int[] threadCounts = {
                1,
                2,
                4,
                8,
                16,
                32,
                64
        };

        for (int threadCount : threadCounts) {

            long time = measure(() -> {
                ExecutorService executor =
                        Executors.newFixedThreadPool(threadCount);

                List<Future<Long>> futures = new ArrayList<>();

                for (int i = 0; i < taskCount; i++) {
                    int value = i;

                    Future<Long> future =
                            executor.submit(() -> cpuWork(value));

                    futures.add(future);
                }

                long sum = 0;

                for (Future<Long> future : futures) {
                    try {
                        sum += future.get();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    } catch (ExecutionException e) {
                        throw new RuntimeException(e);
                    }
                }

                executor.shutdown();

                // 결과를 실제로 사용
                cpuResult = sum;
            });

            System.out.println(
                    "thread=" + threadCount + " : " + time + " ms"
            );
        }

        System.out.println("result: " + cpuResult);
    }

    private static volatile long cpuResult;

    private static long cpuWork(int n) {
        long result = n;

        for (int i = 0; i < 5_000_000; i++) {
            result = result * 31 + i;
        }

        return result;
    }

    /*
     * I/O-bound 작업에서 Thread 수 증가에 따른 성능 비교
     *
     * 결과:
     * thread=1  : 10077 ms
     * thread=2  : 5036 ms
     * thread=4  : 2520 ms
     * thread=8  : 1309 ms
     * thread=16 : 706 ms
     * thread=32 : 404 ms
     * thread=64 : 209 ms
     *
     * 각 작업은 Thread.sleep(100)으로
     * I/O 대기 상황을 흉내냈다.
     *
     * I/O-bound 작업은 대기 시간 동안 CPU를 거의 사용하지 않는다.
     * 따라서 Thread 수를 늘리면 여러 작업의 대기 시간을
     * 서로 겹쳐서 처리할 수 있다.
     *
     * CPU-bound와 달리 Thread 수 증가에 따른
     * 처리시간 감소가 더 오래 유지되었다.
     *
     * 핵심:
     * CPU-bound
     * -> CPU 코어 수가 병목
     * -> Thread를 과도하게 늘리면 효과가 제한됨
     *
     * I/O-bound
     * -> 외부 I/O 대기가 병목
     * -> 더 많은 작업을 동시에 대기시키면 처리량을 높일 수 있음
     */
    static void compareIoBoundThreadCount() {
        int taskCount = 100;

        int[] threadCounts = {
                1,
                2,
                4,
                8,
                16,
                32,
                64
        };

        for (int threadCount : threadCounts) {

            long time = measure(() -> {
                ExecutorService executor =
                        Executors.newFixedThreadPool(threadCount);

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

            System.out.println(
                    "thread=" + threadCount + " : " + time + " ms"
            );
        }
    }

}
