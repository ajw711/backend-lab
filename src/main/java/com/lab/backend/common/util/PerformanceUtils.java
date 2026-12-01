package com.lab.backend.common.util;

public class PerformanceUtils {

    public static long measure(Runnable runnable) {
        // 시작 시간 기록
        long start = System.nanoTime();
        // runnable 실행
        runnable.run();
        // 종료 시간 기록
        return (System.nanoTime() - start) / 1_000_000;
    }
}
