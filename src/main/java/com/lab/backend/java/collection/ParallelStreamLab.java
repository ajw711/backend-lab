package com.lab.backend.java.collection;

import java.util.ArrayList;
import java.util.List;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class ParallelStreamLab {

    public static void main(String[] args) {
        compareStreamAndParallelStream();
        verifySharedMutableStateIssue();
        compareBlockingIo();
    }

    /*
     * 가벼운 작업에서는 parallelStream이 오히려 느릴 수 있었다.
     * 하지만 원소 하나당 CPU 연산량을 크게 늘리자
     * parallelStream이 훨씬 빠르게 측정됐다.
     *
     * 이유:
     * - parallelStream은 작업을 여러 개로 분할한다.
     * - ForkJoinPool의 여러 스레드가 작업을 병렬 처리한다.
     * - 작업 자체가 충분히 무거우면
     *   분할/스케줄링/병합 비용보다 병렬 처리 이득이 커진다.
     *
     * 실무:
     * - 데이터 개수만 많다고 parallelStream이 유리한 것은 아니다.
     * - 원소 하나당 CPU 연산량이 충분히 큰 CPU-bound 작업에서
     *   병렬 처리 효과가 나타날 가능성이 크다.
     */
    static void compareStreamAndParallelStream() {
        List<Integer> numbers = new ArrayList<>();

        for (int i=0; i<100000; i++) {
            numbers.add(i);
        }

        long streamTime = measure(() -> {
            numbers.stream()
                    .mapToLong(n -> cpuWork(n))
                    .sum();
        });

        long parallelStreamTime = measure(() -> {
            numbers.parallelStream()
                    .mapToLong(n -> cpuWork(n))
                    .sum();
        });

        System.out.println("stream : " + streamTime + " ms");
        System.out.println("parallelStream : " + parallelStreamTime + " ms");
    }

    /*
     * parallelStream 내부에서 외부의 mutable 객체(ArrayList)를
     * 여러 스레드가 동시에 수정하면 race condition이 발생할 수 있다.
     *
     * ArrayList는 thread-safe하지 않기 때문에
     * result.size()가 기대값보다 작거나 실행마다 달라질 수 있다.
     *
     * parallelStream에서는 가능하면 외부 공유 상태를 변경하지 않고,
     * collect/toList 같은 스트림 자체의 수집 연산을 사용하는 편이 안전하다.
     *
     * parallelStream 내부에서 외부 ArrayList를 동시에 수정했다.
     *
     * ArrayList는 thread-safe하지 않기 때문에
     * 여러 스레드가 동시에 add()하면 race condition이 발생한다.
     *
     * 결과:
     * - size가 기대값과 달라질 수 있음
     * - 데이터가 누락될 수 있음
     * - ArrayIndexOutOfBoundsException 같은 예외가 발생할 수도 있음
     *
     * ArrayIndexOutOfBoundsException
     * Index 2819 out of bounds for length 2776
     */
    static void verifySharedMutableStateIssue() {
        List<Integer> numbers = new ArrayList<>();

        for (int i=0; i<100000; i++) {
            numbers.add(i);
        }
        List<Integer> result = new ArrayList<>();

        numbers.parallelStream()
                .forEach(n -> {
                   result.add(n);
                });

        System.out.println("expected: " + numbers.size());
        System.out.println("actual  : " + result.size());
    }

    /*
     * Blocking 작업 비교
     *
     * 결과:
     * stream         : 5633 ms
     * parallelStream : 429 ms
     *
     * stream
     * - 작업을 순차적으로 처리
     * - 각 작업의 대기 시간이 누적됨
     *
     * parallelStream
     * - 여러 작업을 동시에 처리
     * - blocking 대기 시간이 겹치면서 전체 시간은 크게 줄어들 수 있음
     *
     * 하지만 실무 주의:
     * - parallelStream은 기본적으로 ForkJoinPool.commonPool()을 사용한다.
     * - blocking I/O가 많으면 common pool worker가 대기 상태로 오래 묶일 수 있다.
     * - 같은 JVM의 다른 parallelStream / CompletableFuture 작업에도 영향을 줄 수 있다.
     *
     * 결론:
     * - blocking 작업에서 빨라 보인다고 해서 parallelStream을 I/O 처리용으로
     *   무조건 사용하는 것은 위험하다.
     * - I/O 병렬성은 별도 Executor나 Virtual Thread 같은 방식을 검토하는 편이 낫다.
     */
    static void compareBlockingIo() {
        List<Integer> numbers = new ArrayList<>();

        for (int i = 0; i < 100; i++) {
            numbers.add(i);
        }

        long streamTime = measure(() -> {
            numbers.stream()
                    .forEach(n -> {
                        // Thread.sleep(50)
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(e);
                        }
                    });
        });

        long parallelStreamTime = measure(() -> {
            numbers.parallelStream()
                    .forEach(n -> {
                        try {
                            Thread.sleep(50);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException(e);
                        }
                    });
        });

        System.out.println("blocking stream : " + streamTime + " ms");
        System.out.println("blocking parallelStream : " + parallelStreamTime + " ms");
    }

    private static long cpuWork(int n) {
        long result = n;

        for (int i=0; i < 10_000; i++) {
            result = result * 31 + i;
        }
        return result;
    }
}
