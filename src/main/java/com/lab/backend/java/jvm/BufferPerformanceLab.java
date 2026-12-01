package com.lab.backend.java.jvm;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class BufferPerformanceLab {

    static void main(String[] args) {
        //compareHeapAndDirectBufferAllocation();
        compareHeapAndDirectBufferIo();
    }

    /*
     * HeapBuffer vs DirectBuffer 생성 비용 비교
     *
     * 결과:
     * HeapBuffer allocation   : 123 ms
     * DirectBuffer allocation : 240 ms
     *
     * HeapBuffer:
     * - JVM Heap 영역에 생성됨
     * - 일반 객체/배열 할당과 비슷하게 처리됨
     *
     * DirectBuffer:
     * - JVM Heap 밖의 native memory를 사용함
     * - native memory 확보/관리 비용이 추가될 수 있음
     *
     * 따라서 버퍼 생성 자체는
     * DirectBuffer가 HeapBuffer보다 더 비쌀 수 있다.
     *
     * 핵심:
     * DirectBuffer의 장점은 "생성이 빠르다"가 아니라
     * 주로 I/O 처리 과정에서 불필요한 메모리 복사를 줄일 수 있다는 점이다.
     */
    static void compareHeapAndDirectBufferAllocation() {
        int bufferSize = 10 * 1024 * 1024;
        int count = 100;

        long heapTime = measure(() -> {
            for (int i = 0; i < count; i++) {
                ByteBuffer buffer = ByteBuffer.allocate(bufferSize);
            }
        });

        long directTime = measure(() -> {
            for (int i = 0; i < count; i++) {
                ByteBuffer buffer = ByteBuffer.allocateDirect(bufferSize);
            }
        });

        System.out.println("HeapBuffer allocation  : " + heapTime + " ms");
        System.out.println("DirectBuffer allocation: " + directTime + " ms");
    }

    /*
     * HeapBuffer vs DirectBuffer I/O 비교
     *
     * 결과:
     * HeapBuffer I/O   : 8 ms
     * DirectBuffer I/O : 1 ms
     *
     * HeapBuffer:
     * - JVM Heap에 존재
     * - FileChannel 같은 native I/O로 데이터를 넘길 때
     *   중간 복사 비용이 발생할 수 있음
     *
     * DirectBuffer:
     * - Heap 밖의 native memory를 사용
     * - OS I/O와 직접 연결하기 유리하여
     *   반복적인 I/O에서 복사 비용을 줄일 수 있음
     *
     * 핵심:
     * DirectBuffer는 생성 비용은 더 비쌀 수 있지만,
     * I/O 처리에서는 더 유리할 수 있다.
     *
     * 단:
     * 파일 시스템 캐시, OS, 디스크 상태 등에 영향을 많이 받으므로
     * 한 번의 측정값만으로 항상 DirectBuffer가 몇 배 빠르다고
     * 일반화하면 안 된다.
     */
    static void compareHeapAndDirectBufferIo() {
        int bufferSize = 1024 * 1024;
        int count = 100;

        ByteBuffer heapBuffer = ByteBuffer.allocate(bufferSize);
        ByteBuffer directBuffer = ByteBuffer.allocateDirect(bufferSize);

        // 1MB 버퍼 데이터 채우기
        for (int i=0; i<count; i++) {
            heapBuffer.put((byte) 1);
            directBuffer.put((byte) 1);
        }

        heapBuffer.flip();
        directBuffer.flip();

        Path heapPath = Path.of("heap-buffer-test.bin");
        Path directPath = Path.of("direct-buffer-test.bin");

        long heapTime = measure(() -> {
            try (FileChannel channel = FileChannel.open(
                    heapPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
            )) {
                for (int i=0; i < count; i++) {
                    heapBuffer.rewind();

                    while (heapBuffer.hasRemaining()) {
                        channel.write(heapBuffer);
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException();
            }
        });

        long directTime = measure(() -> {
            try (FileChannel channel = FileChannel.open(
                    directPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
            )) {
                for (int i = 0; i < count; i++) {
                    directBuffer.rewind();

                    while (directBuffer.hasRemaining()) {
                        channel.write(directBuffer);
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("HeapBuffer I/O  : " + heapTime + " ms");
        System.out.println("DirectBuffer I/O: " + directTime + " ms");
    }
}
