package com.lab.backend.java.collection;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class StreamPerformanceLab {

    private final static int MAX_INT = 1000_000;

    public static void main(String[] args) {
        compareLoopAndStream();
        compareBoxedStreamAndIntStream();
        verifyLazyEvaluation();
    }

    /**
    1 ~ 1,000,000 정수 중
    짝수만 골라서
    각 값을 제곱하고
    합계를 구한다.
     */
    /*
     * 결과:
     * for-loop : 2 ms
     * Stream   : 12 ms
     *
     * 동일한 결과를 계산하지만 단순 반복 작업에서는
     * for-loop가 Stream보다 빠르게 측정됐다.
     *
     * for-loop
     * - 반복과 조건 분기가 직접 수행됨
     * - 추가적인 Stream pipeline 비용이 적음
     *
     * Stream
     * - filter/map 등의 pipeline을 구성하고 처리하는 비용이 존재
     * - List<Integer>이므로 primitive 연산 시 unboxing도 발생
     *
     * 실무:
     * - 단순하고 성능이 중요한 반복 연산은 for-loop가 유리할 수 있음
     * - 복잡한 데이터 변환/필터링은 Stream이 가독성과 표현력에서 유리할 수 있음
     *
     * 단, 1회 측정값만으로 일반적인 성능 우열을 단정하면 안 됨.
     */
    static void compareLoopAndStream() {
        long[] loopResult = new long[1];
        long[] streamResult = new long[1];

        long loopTime = measure(() -> {
            long sum = 0;

            for (int i = 1; i <= MAX_INT; i++) {
                if (i % 2 == 0) {
                    sum += (long) i * i;
                }
            }

            loopResult[0] = sum;
        });

        List<Integer> numbers = new ArrayList<>();
        for (int i = 1; i <= MAX_INT; i++) {
            numbers.add(i);
        }

        long streamTime = measure(() -> {
            streamResult[0] = numbers.stream()
                    .filter(n -> n % 2 == 0)
                    .mapToLong(n -> (long) n * n)
                    .sum();
        });

        System.out.println("loop sum   : " + loopResult[0]);
        System.out.println("stream sum : " + streamResult[0]);

        System.out.println("loop time   : " + loopTime + " ms");
        System.out.println("stream time : " + streamTime + " ms");
    }

    /*
     * 결과:
     * Stream<Integer> : 20 ms
     * IntStream       : 8 ms
     *
     * Stream<Integer>
     * - Integer 객체를 다룸
     * - 산술 연산 시 unboxing이 발생할 수 있음
     * - 객체 기반 처리 비용이 존재
     *
     * IntStream
     * - primitive int를 직접 처리
     * - boxing/unboxing 비용을 줄일 수 있음
     * - 숫자 연산 중심에서는 일반 Stream<Integer>보다 유리할 수 있음
     *
     * 실무:
     * - 숫자 대량 연산이라면 IntStream / LongStream / DoubleStream을 고려
     * - 단순히 Stream 문법을 쓰기 위해 Stream<Integer>로 변환하면
     *   불필요한 boxing 비용이 생길 수 있음
     */
    static void compareBoxedStreamAndIntStream() {
        long[] boxedResult = new long[1];
        long[] intStreamResult = new long[1];
        // 1. List<Integer> 준비
        List<Integer> numbers = new ArrayList<>();
        for (int i = 1; i <= MAX_INT; i++) {
            numbers.add(i);
        }

        // 2. Stream<Integer> 방식
        long boxedStreamTime = measure(() -> {
            // 짝수 필터
            boxedResult[0] = numbers.stream()
                    .filter(n -> n % 2 == 0)
            // 제곱
                    .mapToLong(n -> (long) n * n)
            // 합계
                    .sum();
        });

        // 3. IntStream 방식
        long intStreamTime = measure(() -> {
            // 1 ~ MAX_INT 범위
            intStreamResult[0] = IntStream.rangeClosed(1, MAX_INT)
            // 짝수 필터
                    .filter(n -> n % 2 == 0)
            // 제곱
                    .mapToLong(n -> (long) n * n)
            // 합계
                    .sum();
        });

        // 4. 결과값과 시간 출력
        System.out.println("boxed result : " + boxedResult[0]);
        System.out.println("int result   : " + intStreamResult[0]);

        System.out.println("boxed stream : " + boxedStreamTime + " ms");
        System.out.println("int stream   : " + intStreamTime + " ms");
    }

    /*
     * Stream의 filter, map 같은 중간 연산은 바로 실행되지 않는다.
     * 최종 연산(toList, count, sum, reduce 등)이 호출될 때
     * 실제 파이프라인이 실행된다.
     *
     * 이를 lazy evaluation이라고 한다.
     */
    static void verifyLazyEvaluation() {
        List<Integer> numbers = List.of(1, 2, 3, 4, 5);

        numbers.stream()
                .filter(n -> {
                    System.out.println("filter 실행: " + n);
                    return n % 2 == 0;
                });

        numbers.stream()
                .filter(n -> {
                    System.out.println("filter execute: " + n);
                    return n % 2 == 0;
                })
                .toList();

    }
}
