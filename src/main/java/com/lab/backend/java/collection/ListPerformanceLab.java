package com.lab.backend.java.collection;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * ArrayList / LinkedList 성능 비교 실습
 *
 * 핵심:
 * 1. ArrayList는 배열 기반이라 random access에 강하다.
 * 2. LinkedList는 노드 탐색이 필요해 index 기반 접근에 약하다.
 * 3. LinkedList의 삽입/삭제 O(1)은 "노드 위치를 이미 알고 있을 때"의 이야기다.
 * 4. 일반적인 List 사용에서는 ArrayList가 기본 선택인 경우가 많다.
 */
public class ListPerformanceLab {

    private static final int SIZE = 100000;

    public static void main(String[] args) {
        sequentialInsert();
        randomAccess();
        middleInsert();
        initialCapacity();
    }

    private static void initialCapacity() {
        // ArrayList는 내부 배열의 capacity가 부족하면
        // 더 큰 배열을 새로 만들고 기존 원소들을 복사해야 한다.
        //
        // 예상 데이터 크기를 알고 있다면 초기 capacity를 지정해서
        // resize와 배열 복사 횟수를 줄일 수 있다.
        //
        // 단, 데이터가 적으면 차이가 매우 작아서 측정 결과에 잘 드러나지 않을 수 있다.
        long defaultCapacity = measure(() -> {
            List<Integer> list = new ArrayList<>();

            for (int i = 0; i < SIZE; i++) {
                list.add(i);
            }
        });

        long predefinedCapacity = measure(() -> {
            List<Integer> list = new ArrayList<>(SIZE);

            for (int i = 0; i < SIZE; i++) {
                list.add(i);
            }
        });

        System.out.println();
        System.out.println("=== Initial Capacity ===");
        System.out.println("Default      : " + defaultCapacity + " ms");
        System.out.println("Pre-allocated: " + predefinedCapacity + " ms");
    }

    private static void middleInsert() {
        // ArrayList:
        // 중간에 값을 삽입하면 뒤의 원소들을 한 칸씩 이동시켜야 하므로 O(n).
        // 다만 배열의 연속된 영역을 복사하는 작업은 실제로 매우 빠르다.
        //
        // LinkedList:
        // 노드 연결 자체만 보면 삽입은 O(1)이지만,
        // add(index, value)를 사용하면 먼저 index 위치의 노드를 찾아야 하므로 O(n).
        //
        // 따라서 "LinkedList는 중간 삽입이 빠르다"는 말은
        // 삽입할 노드 위치를 이미 알고 있을 때에 더 정확하다.
        List<Integer> arrayList = new ArrayList<>();
        List<Integer> linkedList = new LinkedList<>();

        for (int i=0; i<SIZE; i++) {
            arrayList.add(i);
            linkedList.add(i);
        }

        long arrayListTime = measure(() -> {
            for (int i=0; i<1000; i++) {
                arrayList.add(arrayList.size() / 2, -1);
            }
        });

        long linkedListTime = measure(() -> {
            for (int i = 0; i < 1000; i++) {
                linkedList.add(linkedList.size() / 2, -1);
            }
        });


        System.out.println();
        System.out.println("=== Middle Insert ===");
        System.out.println("ArrayList : " + arrayListTime + " ms");
        System.out.println("LinkedList: " + linkedListTime + " ms");

    }

    private static void randomAccess() {
        // ArrayList:
        // 내부 배열에서 index를 통해 바로 접근할 수 있으므로 O(1).
        //
        // LinkedList:
        // 원하는 index의 노드를 찾기 위해 앞 또는 뒤에서부터 노드를 순회해야 하므로 O(n).
        //
        // 따라서 random access가 반복될수록 성능 차이가 크게 벌어진다.
        List<Integer> arrayList = new ArrayList<>();
        List<Integer> linkedList = new LinkedList<>();

        for (int i=0; i<SIZE; i++) {
            arrayList.add(i);
            linkedList.add(i);
        }

        int[] indexes = {
                10,
                SIZE / 4,
                SIZE / 2,
                SIZE - 10,
        };

        long arrayListTime = measure(() -> {
            long sum = 0;
            for (int i=0; i<10000; i++) {
                for (int index : indexes) {
                    sum += arrayList.get(index);
                }
            }
            blackhole(sum);
        });

        long linkedListTime = measure(() -> {
            long sum = 0;

            for (int i = 0; i < 10_000; i++) {
                for (int index : indexes) {
                    sum += linkedList.get(index);
                }
            }

            blackhole(sum);
        });

        System.out.println();
        System.out.println("=== Random Access ===");
        System.out.println("ArrayList : " + arrayListTime + " ms");
        System.out.println("LinkedList: " + linkedListTime + " ms");
    }

    public static void sequentialInsert() {
        // ArrayList:
        // 내부 배열 끝에 순차적으로 추가하므로 대부분 O(1).
        // capacity가 부족할 때만 더 큰 배열을 만들고 기존 데이터를 복사한다.
        //
        // LinkedList:
        // 마지막 노드(tail)를 알고 있기 때문에 뒤에 추가하는 작업은 O(1).
        //
        // 따라서 단순 순차 삽입만 비교하면 두 자료구조 모두 큰 차이가 나지 않을 수 있다.

        List<Integer> arrayList = new ArrayList<>();
        List<Integer> linkedList = new LinkedList<>();

        for (int i=1; i<=SIZE; i++) {
            arrayList.add(i);
        }

        for (int i=1; i<=SIZE; i++) {
            linkedList.add(i);
        }


        long arrayListTime = measure(() -> {
           List<Integer> list = new ArrayList<>();

           for (int i=0; i<SIZE; i++) {
               list.add(i);
           }
        });

        long linkedListTime = measure(() -> {
            List<Integer> list = new LinkedList<>();

            for (int i=0; i<SIZE; i++) {
                list.add(i);
            }
        });

        System.out.println("=== Sequential Insert ===");
        System.out.println("ArrayList : " + arrayListTime + " ms");
        System.out.println("LinkedList: " + linkedListTime + " ms");
    }

    private static long measure(Runnable runnable) {
        // 시작 시간 기록
        long start = System.nanoTime();
        // runnable 실행
        runnable.run();
        // 종료 시간 기록
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static void blackhole(long value) {
        if (value == Long.MIN_VALUE) {
            System.out.println(value);
        }
    }
}
