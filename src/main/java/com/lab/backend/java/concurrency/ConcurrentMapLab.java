package com.lab.backend.java.concurrency;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConcurrentMapLab {

    public static void main(String[] args) {
        //verifyConcurrentMapUpdate();
        //verifyConcurrentHashMapCompute();
        verifyComputeIfAbsent();
    }

    /*
     * 여러 스레드가 HashMap의 같은 key 값을 동시에 증가시키면
     * read-modify-write 경쟁 때문에 lost update가 발생할 수 있다.
     *
     * 현재 로직:
     * 1. get("count")
     * 2. +1
     * 3. put("count", ...)
     *
     * 이 세 단계가 하나의 원자적 연산이 아니기 때문에
     * 여러 스레드가 같은 값을 읽고 같은 결과를 다시 저장할 수 있다.
     *
     * 결과:
     * expected: 3000000
     * actual  : 1111581
     *
     * 주의:
     * 단순히 HashMap을 ConcurrentHashMap으로 바꾸는 것만으로는
     * get() + put() 전체가 원자적이 되는 것은 아니다.
     * 원자적 갱신에는 compute(), merge() 같은 연산이 필요하다.
     */
    static void verifyConcurrentMapUpdate() {
        Map<String, Integer> map = new HashMap<>();
        map.put("count", 0);
        int threadCount = 3;
        int repeat = 1_000_000;
        int expected = threadCount * repeat;


        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {

                for (int j = 0; j < repeat; j++) {
                    Integer current = map.get("count");
                    map.put("count", current + 1);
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
        System.out.println("expected: " + expected);
        System.out.println("actual  : " + map.get("count"));

    }

    /*
     * ConcurrentHashMap + compute()
     *
     * 기존 get() + put() 방식은
     * 읽기와 쓰기가 별도 연산이기 때문에 여러 스레드가 같은 값을 읽고
     * 서로의 갱신을 덮어쓰는 lost update가 발생할 수 있었다.
     *
     * compute()는 특정 key에 대한 값 계산과 갱신을
     * 원자적으로 수행할 수 있도록 제공한다.
     *
     * 결과:
     * expected: 3000000
     * actual  : 3000000
     *
     * 따라서 ConcurrentHashMap을 사용할 때도
     * read-modify-write 작업은 단순 get()/put() 조합보다
     * compute(), merge() 같은 원자적 갱신 API를 사용하는 것이 중요하다.
     */
    static void verifyConcurrentHashMapCompute() {
        Map<String, Integer> map = new ConcurrentHashMap<>();
        map.put("count", 0);

        int threadCount = 3;
        int repeat = 1_000_000;
        int expected = threadCount * repeat;

        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < repeat; j++) {
                    // compute()로 "count" 값을 +1
                    map.compute("count", (k, v) -> v == null ? 0 : v +1);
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

        System.out.println("expected: " + expected);
        System.out.println("actual  : " + map.get("count"));
    }

    /*
     * computeIfAbsent()는 key가 없을 때만 값을 생성한다.
     *
     * 여러 스레드가 동시에 같은 key를 요청해도
     * ConcurrentHashMap에서는 해당 key에 대한 값 생성이 안전하게 처리된다.
     *
     * 결과:
     * - "값 생성" 로직은 한 번 실행됨
     * - 모든 Thread는 동일한 값 100을 조회
     * - 최종 map: {user:1=100}
     *
     * 실무:
     * - 캐시 초기화
     * - key별 List/Set 생성
     * - 값이 없을 때만 생성해야 하는 경우
     * 등에 사용할 수 있다.
     *
     * compute()
     * -> 기존 값이 있든 없든 계산/갱신
     *
     * computeIfAbsent()
     * -> 값이 없을 때만 생성
     */
    static void verifyComputeIfAbsent() {
        Map<String, Integer> map = new ConcurrentHashMap<>();

        int threadCount = 3;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                Integer value = map.computeIfAbsent("user:1", key -> {
                    System.out.println("값 생성");
                    return 100;
                });

                System.out.println(
                        Thread.currentThread().getName()
                                + " -> " + value
                );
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

        System.out.println("map: " + map);
    }
}
