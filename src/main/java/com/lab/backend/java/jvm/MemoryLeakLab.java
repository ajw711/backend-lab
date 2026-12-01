package com.lab.backend.java.jvm;

import java.util.HashMap;
import java.util.Map;

public class MemoryLeakLab {

    static void main(String[] args) throws InterruptedException{
        verifyCollectionMemoryLeak();

    }

    /*
     * Collection에 의한 메모리 누수 형태 확인
     *
     * 결과:
     * before                  : 3 MB
     * after put               : 51 MB
     * after GC without remove : 52 MB
     * after clear + GC        : 2 MB
     *
     * Map에 byte[] 객체를 계속 저장하자 Heap 사용량이 증가했다.
     *
     * System.gc()를 실행해도 cache가 객체를 계속 참조하고 있으므로
     * 해당 객체들은 reachable 상태이며 GC가 회수할 수 없다.
     *
     * cache.clear()로 참조를 제거한 뒤 GC가 수행되자
     * 사용 메모리가 다시 크게 감소했다.
     *
     * 핵심:
     * GC가 있어도 애플리케이션이 불필요한 객체의 참조를 계속 유지하면
     * 메모리는 회수되지 않는다.
     *
     * 이런 형태는 캐시, Map/List 누적, listener 미해제 등에서
     * 메모리 누수처럼 나타날 수 있다.
     */
    static void verifyCollectionMemoryLeak() throws InterruptedException {
        Runtime runtime = Runtime.getRuntime();

        Map<Integer, byte[]> cache = new HashMap<>();

        System.out.println("before: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");

        for (int i = 0; i < 500; i++) {
            cache.put(i, new byte[100 * 1024]);
        }

        System.out.println("after put: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");

        System.gc();
        Thread.sleep(1000);

        System.out.println("after GC without remove: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");

        cache.clear();

        System.gc();
        Thread.sleep(1000);

        System.out.println("after clear + GC: " +
                (runtime.totalMemory() - runtime.freeMemory()) / 1024 / 1024 + " MB");
    }
}
