package com.lab.backend.spring.aop;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class AsyncLabServiceTest {

    @Autowired
    private AsyncLabService asyncLabService;

    @Test
    void asyncThreadTest() throws InterruptedException {
        System.out.println(
                "caller thread = " + Thread.currentThread().getName()
        );

        asyncLabService.asyncMethod();
        Thread.sleep(1000);
    }

    @Test
    void customThreadPoolTest() throws InterruptedException {
        for (int i = 0; i < 6; i++) {
            asyncLabService.asyncPoolTest(i);
        }

        Thread.sleep(7000);
    }


    /*
     * ThreadPool 포화 상태에서 reject 확인
     *
     * 설정:
     * corePoolSize = 2
     * maxPoolSize = 4
     * queueCapacity = 2
     *
     * 결과:
     * task 0,1 -> core Thread에서 실행
     * task 2,3 -> queue에서 대기
     * task 4,5 -> maxPoolSize까지 Thread 추가 생성
     * task 6 -> TaskRejectedException 발생
     *
     * 즉 동시에 처리/대기 가능한 작업은
     * 최대 Thread 4개 + Queue 2개 = 6개였다.
     *
     * 이 한계를 초과한 작업은 rejection policy에 따라 거절될 수 있다.
     *
     * 핵심:
     * Thread Pool은 무한히 요청을 받아주는 구조가 아니다.
     * pool size와 queue 크기를 모두 소진하면
     * 새로운 작업은 reject될 수 있다.
     */
    @Test
    void rejectedTaskTest() throws InterruptedException {
        for (int i = 0; i < 7; i++) {
            try {
                asyncLabService.asyncPoolTest(i);
            } catch (Exception e) {
                System.out.println(
                        "rejected task=" + i +
                                ", exception=" + e.getClass().getSimpleName()
                );
            }
        }

        Thread.sleep(7000);
    }

    @Test
    void asyncResultTest() {
        CompletableFuture<String> future1 =
                asyncLabService.asyncResult(1);

        CompletableFuture<String> future2 =
                asyncLabService.asyncResult(2);

        future1
                .thenAccept(result ->
                        System.out.println("success: " + result)
                );

        future2
                .exceptionally(e -> {
                    System.out.println(
                            "fail: " + e.getMessage()
                    );
                    return null;
                });

        CompletableFuture.allOf(future1, future2)
                .handle((result, e) -> null)
                .join();
    }

    @Test
    @Transactional
    void asyncTransactionTest() {

        boolean callerActive =
                TransactionSynchronizationManager.isActualTransactionActive();

        System.out.println(
                "caller thread = " + Thread.currentThread().getName()
                        + ", transaction active = " + callerActive
        );

        CompletableFuture<Void> future =
                asyncLabService.asyncCheckTransaction();

        future.join();
    }

    @Test
    @Transactional
    void asyncTransactionTest2() {

        boolean callerActive =
                TransactionSynchronizationManager.isActualTransactionActive();

        System.out.println(
                "caller thread = " + Thread.currentThread().getName()
                        + ", transaction active = " + callerActive
        );

        CompletableFuture<Void> future =
                asyncLabService.asyncCheckTransaction2();

        future.join();
    }

    @Test
    void asyncVoidExceptionTest() throws InterruptedException {
        try {
            asyncLabService.asyncVoidFail();
            System.out.println("caller continue");
        } catch (Exception e) {
            System.out.println("caller catch: " + e.getMessage());
        }

        Thread.sleep(1000);
    }
}