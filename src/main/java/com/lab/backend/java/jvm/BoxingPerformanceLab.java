package com.lab.backend.java.jvm;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class BoxingPerformanceLab{

    static void main(String[] args) throws InterruptedException {
        //comparePrimitiveAndWrapper();
        comparePrimitiveArrayAndWrapperArray();
    }

    private static volatile int primitiveSink;
    private static volatile Integer wrapperSink;

    /*
     * primitive int vs wrapper Integer 성능 비교
     *
     * 결과:
     * primitive int   : 4 ms
     * wrapper Integer : 39 ms
     *
     * primitive int는 값을 직접 연산한다.
     *
     * Integer는 wrapper 객체이므로
     * sum += i 과정에서 개념적으로
     *
     * Integer -> int unboxing
     * int 연산
     * int -> Integer boxing
     *
     * 과정이 반복된다.
     *
     * 따라서 단순 수치 연산에서는 primitive가
     * wrapper보다 훨씬 적은 비용으로 처리될 수 있다.
     *
     * 이번 결과에서는 Integer 방식이 약 10배 느렸다.
     *
     * 참고:
     * 결과가 음수가 된 것은 int 범위를 초과하면서
     * overflow가 발생했기 때문이다.
     *
     * 핵심:
     * 숫자 계산 자체가 목적이라면 primitive 타입을 우선 고려하고,
     * null 표현이나 제네릭/컬렉션 사용 등 객체 타입이 필요한 경우
     * wrapper 타입을 사용한다.
     */
    static void comparePrimitiveAndWrapper() {
        int loopCount = 10_000_000;

        long primitiveTime = measure(() -> {
            int sum = 0;

            for (int i = 0; i < loopCount; i++) {
                sum += i;
            }

            primitiveSink = sum;
        });

        long wrapperTime = measure(() -> {
            Integer sum = 0;

            for (int i = 0; i < loopCount; i++) {
                sum += i;
            }

            wrapperSink = sum;
        });

        System.out.println("primitive int  : " + primitiveTime + " ms");
        System.out.println("wrapper Integer: " + wrapperTime + " ms");
        System.out.println("primitive result: " + primitiveSink);
        System.out.println("wrapper result  : " + wrapperSink);
    }

    /*
     * int[] vs Integer[] 메모리 사용량 비교
     *
     * 결과:
     * before          : 2 MB
     * after int[]     : 21 MB
     * after Integer[] : 121 MB
     *
     * int[]:
     * - 배열 내부에 primitive int 값 자체를 저장
     * - int는 원소당 4바이트
     * - 5,000,000개면 대략 20MB 수준
     *
     * Integer[]:
     * - 배열에는 Integer 객체 자체가 아니라 객체 참조가 저장됨
     * - 각 원소마다 Integer 객체도 별도로 존재할 수 있음
     * - 따라서 참조 배열 + Integer 객체 메모리가 모두 필요함
     *
     * 결과적으로 wrapper 기반 데이터 구조는
     * primitive 배열보다 훨씬 많은 Heap을 사용할 수 있다.
     *
     * 핵심:
     * 대량 숫자 데이터를 단순 계산/저장하는 경우
     * primitive 타입이 메모리 측면에서도 훨씬 유리하다.
     */
    static void comparePrimitiveArrayAndWrapperArray() throws InterruptedException {
        int size = 5_000_000;

        Runtime runtime = Runtime.getRuntime();

        System.gc();
        Thread.sleep(500);

        long before =
                runtime.totalMemory() - runtime.freeMemory();

        int[] primitiveArray = new int[size];

        long afterPrimitive =
                runtime.totalMemory() - runtime.freeMemory();

        Integer[] wrapperArray = new Integer[size];

        for (int i = 0; i < size; i++) {
            wrapperArray[i] = i;
        }

        long afterWrapper =
                runtime.totalMemory() - runtime.freeMemory();

        System.out.println("before          : " + before / 1024 / 1024 + " MB");
        System.out.println("after int[]     : " + afterPrimitive / 1024 / 1024 + " MB");
        System.out.println("after Integer[] : " + afterWrapper / 1024 / 1024 + " MB");

        System.out.println("primitive sample: " + primitiveArray[size - 1]);
        System.out.println("wrapper sample  : " + wrapperArray[size - 1]);
    }
}
