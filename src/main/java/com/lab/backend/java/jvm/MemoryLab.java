package com.lab.backend.java.jvm;

import java.util.ArrayList;
import java.util.List;

public class MemoryLab {

    public static void main(String[] args) throws InterruptedException  {
        //verifyHeapUsage();
        //verifyAutomaticGc();
        //verifyObjectPromotion();
        verifyFullGc();
    }

    /*
     * Heap 메모리 사용량 확인
     *
     * 결과:
     * before              : 3 MB
     * after allocation    : 51 MB
     * after clear + GC    : 2 MB
     *
     * 약 50MB의 byte[] 객체를 생성하고 List가 참조하도록 하자
     * Heap 사용량이 약 50MB 증가했다.
     *
     * List.clear()를 호출하면 byte[] 객체에 대한 참조가 제거되어
     * GC 대상이 될 수 있다.
     *
     * 이후 GC가 수행되면서 사용 중인 Heap 메모리가 다시 감소했다.
     *
     * 핵심:
     * 참조가 살아 있는 객체는 GC가 회수할 수 없다.
     * 참조가 끊겨 unreachable 상태가 되어야 GC 대상이 된다.
     */
    static void verifyHeapUsage() throws InterruptedException {
        Runtime runtime = Runtime.getRuntime();

        long before =
                runtime.totalMemory() - runtime.freeMemory();

        System.out.println("before: " +
                before / 1024 / 1024 + " MB");

        List<byte[]> objects = new ArrayList<>();

        for (int i = 0; i < 500; i++) {
            objects.add(new byte[100 * 1024]);
        }

        long afterAllocation =
                runtime.totalMemory() - runtime.freeMemory();

        System.out.println("after allocation: " +
                afterAllocation / 1024 / 1024 + " MB");

        objects.clear();
        System.gc();
        Thread.sleep(1000);

        long afterGc = runtime.totalMemory() - runtime.freeMemory();
        System.out.println("after clear + GC: " +
                afterGc / 1024 / 1024 + " MB");
    }

    /*
     * Automatic GC 확인
     *
     * JVM 옵션:
     * -Xms128m -Xmx128m -Xlog:gc
     *
     * System.gc()를 호출하지 않고 객체를 반복 생성했다.
     * List가 일정 크기를 넘으면 clear()하여 기존 객체의 참조를 제거했다.
     *
     * Heap 사용량이 증가하면서 JVM이 자동으로 GC를 수행했다.
     *
     * 예:
     * 65M -> 37M
     * 95M -> 34M
     * 98M -> 27M
     *
     * 참조가 제거된 객체가 GC에 의해 실제로 회수되는 것을 확인했다.
     *
     * 반면 94M -> 94M처럼 GC 후에도 메모리가 줄지 않는 경우도 있었다.
     * GC가 실행되더라도 아직 reachable한 객체는 회수할 수 없기 때문이다.
     *
     * 핵심:
     * - GC는 JVM이 Heap 상태를 보고 자동 수행한다.
     * - 객체가 unreachable 상태여야 회수 가능하다.
     * - GC 실행 자체가 메모리 회수를 보장하는 것은 아니다.
     */
    static void verifyAutomaticGc() {
        List<byte[]> objects = new ArrayList<>();

        for (int i = 0; i < 10_000; i++) {
            objects.add(new byte[100 * 1024]);

            if (objects.size() > 500) {
                objects.clear();
            }

            if (i % 100 == 0) {
                System.out.println("created: " + i);
            }
        }
    }

    /*
     * Young -> Old 객체 승격 확인
     *
     * 결과:
     * GC(22) Old regions: 5 -> 6
     * GC(25) Old regions: 6 -> 7
     *
     * survivors 리스트가 객체 참조를 계속 유지했기 때문에
     * 해당 객체들은 Young GC에서 제거되지 않고 계속 살아남았다.
     *
     * 일반적인 객체 생존 흐름:
     *
     * Eden
     *   -> Young GC에서 살아남음
     * Survivor
     *   -> 여러 번 더 살아남음
     * Old
     *
     * Survivor:
     * - Young 영역에 포함됨
     * - Young GC를 살아남은 객체가 잠시 머무는 영역
     * - 계속 살아남으면 Old 영역으로 승격될 수 있음
     *
     * Old:
     * - 오래 살아남은 객체가 저장되는 영역
     * - 이번 로그에서 Old regions가 5 -> 6, 6 -> 7로 증가하여
     *   실제 승격이 발생한 것을 확인했다.
     *
     * Humongous:
     * - G1 GC에서 매우 큰 객체를 별도로 처리하는 영역
     * - Survivor 다음 단계가 아니라 별도의 처리 경로임
     * - 보통 객체 크기가 G1 Region 크기의 절반을 초과하면
     *   Humongous Object로 취급될 수 있음
     *
     * 이전 실험에서는 region size가 1MB였고
     * new byte[1024 * 1024]를 생성했기 때문에
     * 일반적인 Eden -> Survivor -> Old 흐름보다
     * Humongous Region으로 처리되었다.
     *
     * 이번에는 100KB 객체를 사용하여 Humongous Object를 피했고,
     * 일반적인 Young -> Survivor -> Old 승격 흐름을 확인했다.
     *
     * 핵심:
     * - 짧게 사는 객체는 주로 Young 영역에서 회수됨
     * - 살아남은 객체는 Survivor를 거쳐 Old로 승격될 수 있음
     * - 아주 큰 객체는 G1에서 Humongous Region으로 별도 처리될 수 있음
     */
    static void verifyObjectPromotion() {
        List<byte[]> survivors = new ArrayList<>();

        for (int round = 0; round < 100; round++) {

            // 오래 살아남게 할 객체
            // 1MB는 G1에서 Humongous Object로 처리될 수 있으므로 더 작게 생성
            survivors.add(new byte[100 * 1024]);

            // 금방 버려질 객체들
            // 참조를 저장하지 않으므로 GC 대상이 됨
            for (int i = 0; i < 200; i++) {
                byte[] garbage = new byte[100 * 1024];
            }

            if (round % 10 == 0) {
                System.out.println("round: " + round);
            }
        }

        System.out.println("survivors size: " + survivors.size());
    }

    /*
     * Full GC + OutOfMemoryError 확인
     *
     * JVM 옵션:
     * -Xms128m
     * -Xmx128m
     * -Xlog:gc*
     *
     * 객체를 List에 계속 저장하여 참조를 유지했다.
     * 따라서 생성된 객체들이 GC 대상이 되지 않고 Old 영역을 계속 차지했다.
     *
     * 주요 결과:
     *
     * GC(13)
     * Old regions: 128 -> 128
     * Heap: 127M -> 124M
     *
     * Full GC와 Compaction까지 수행했지만
     * 살아있는 객체가 대부분이어서 거의 메모리를 확보하지 못했다.
     *
     * 이후 Young GC에서도:
     * 124M -> 124M
     *
     * 공간을 확보하지 못했고,
     * 결국 새로운 객체를 할당할 공간이 없어
     * OutOfMemoryError: Java heap space가 발생했다.
     *
     * 핵심:
     * - Full GC가 발생한다고 반드시 충분한 메모리가 확보되는 것은 아니다.
     * - reachable한 객체는 GC가 제거할 수 없다.
     * - Heap 대부분이 살아있는 객체로 채워지면
     *   Full GC를 반복해도 결국 OOM이 발생할 수 있다.
     * 새 객체 생성 필요
     *   → Heap 공간 부족
     *   → JVM이 GC 실행
     *   → 그런데 기존 객체들이 전부 reachable, 즉 사용 중
     *   → GC가 확보할 수 있는 공간이 거의 없음
     *   → 새 객체 할당 실패
     *   → OutOfMemoryError
     */
    static void verifyFullGc() {
        List<byte[]> survivors = new ArrayList<>();

        for (int i = 0; i < 2_000; i++) {
            survivors.add(new byte[100 * 1024]);

            if (i % 100 == 0) {
                System.out.println("created: " + i);
            }
        }
        System.out.println("survivors size: " + survivors.size());
    }
}
