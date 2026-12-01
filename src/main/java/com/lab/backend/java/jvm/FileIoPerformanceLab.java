package com.lab.backend.java.jvm;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static com.lab.backend.common.util.PerformanceUtils.measure;

public class FileIoPerformanceLab {

    static void main(String[] args) throws IOException {
        //compareFileWrite();
        compareBufferSizes();
    }

    /*
     * FileOutputStream vs BufferedOutputStream vs FileChannel 쓰기 성능 비교
     *
     * 결과:
     * FileOutputStream     : 105 ms
     * BufferedOutputStream : 88 ms
     * FileChannel          : 100 ms
     *
     * 이번 실험에서는 모든 방식이 8KB 단위로 데이터를 처리했다.
     *
     * FileOutputStream도 이미 8KB씩 한 번에 write하므로
     * 1byte씩 쓰는 경우보다 시스템 호출 횟수가 크게 줄어든다.
     *
     * 따라서 BufferedOutputStream의 내부 버퍼링 효과가
     * 크게 드러나지 않아 세 방식의 성능 차이가 크지 않았다.
     *
     * FileChannel 역시 단순 순차 파일 쓰기에서는
     * 항상 FileOutputStream보다 빠른 것은 아니다.
     *
     * 핵심:
     * I/O 성능은 API 이름보다
     * 실제 write 호출 크기, 버퍼 크기, OS 파일 캐시 등의 영향을 크게 받는다.
     */
    static void compareFileWrite() throws IOException {
        int totalSize = 100 * 1024 * 1024;
        int bufferSize = 8 * 1024;

        byte[] data = new byte[bufferSize];

        long fileTime = measure(() -> {
            try (FileOutputStream fileOutputStream =
                         new FileOutputStream("file-output-test.bin")) {

                int count = totalSize / bufferSize;

                for (int i = 0; i < count; i++) {
                    fileOutputStream.write(data);
                }

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });

        long bufferTime = measure(() -> {
            try (BufferedOutputStream bufferedOutputStream =
                                 new BufferedOutputStream(
                                         new FileOutputStream("buffered-output-test.bin")
                                 )) {

                int count = totalSize / bufferSize;

                for (int i = 0; i < count; i++) {
                    bufferedOutputStream.write(data);
                }

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });

        long channelTime = measure(() -> {
            try (FileChannel channel = FileChannel.open(
                    Path.of("file-channel-test.bin"),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
            )) {

                ByteBuffer heapBuffer = ByteBuffer.wrap(data);
                int count = totalSize / bufferSize;

                for (int i = 0; i < count; i++) {
                    heapBuffer.rewind();

                    while (heapBuffer.hasRemaining()) {
                        channel.write(heapBuffer);
                    }
                }

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });

        System.out.println("FileOutputStream     : " + fileTime + " ms");
        System.out.println("BufferedOutputStream : " + bufferTime + " ms");
        System.out.println("FileChannel          : " + channelTime + " ms");
    }

    /*
     * write 단위(buffer size)에 따른 File I/O 성능 비교
     *
     * 결과:
     * 128 bytes   : 2040 ms
     * 1024 bytes  : 317 ms
     * 8192 bytes  : 99 ms
     * 65536 bytes : 60 ms
     *
     * 동일한 100MB 데이터를 쓰더라도
     * 한 번에 write하는 크기가 작으면 write 호출 횟수가 증가한다.
     *
     * 작은 write를 반복하면
     * JVM -> native -> OS/kernel로 이어지는 I/O 호출 비용이
     * 여러 번 누적되어 처리 시간이 증가한다.
     *
     * buffer size가 커질수록 호출 횟수가 감소하여 성능이 향상되었다.
     *
     * 다만 128B -> 1KB처럼 초기에는 차이가 크지만,
     * 8KB -> 64KB에서는 개선폭이 줄었다.
     *
     * 핵심:
     * I/O 성능은 총 데이터 크기뿐 아니라
     * 얼마나 큰 단위로 몇 번 나누어 처리하느냐의 영향을 크게 받는다.
     *
     * 버퍼를 무조건 크게 만든다고 계속 비례해서 빨라지는 것은 아니다.
     */
    static void compareBufferSizes() {
        int totalSize = 100 * 1024 * 1024;

        int[] bufferSizes = {
                128,        // 128 B
                1024,       // 1 KB
                8 * 1024,   // 8 KB
                64 * 1024   // 64 KB
        };

        for (int bufferSize : bufferSizes) {
            byte[] data = new byte[bufferSize];

            long time = measure(() -> {
                try (FileOutputStream out =
                             new FileOutputStream("buffer-size-test.bin")) {

                    int count = totalSize / bufferSize;

                    for (int i = 0; i < count; i++) {
                        out.write(data);
                    }

                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });

            System.out.println(
                    bufferSize + " bytes : " + time + " ms"
            );
        }
    }
}
