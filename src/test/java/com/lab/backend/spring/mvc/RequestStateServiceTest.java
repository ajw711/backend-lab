package com.lab.backend.spring.mvc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
class RequestStateServiceTest {

    @Autowired
    RequestStateService requestStateService;

    /*
     * Singleton Bean의 요청 상태 공유 문제 확인
     *
     * 실행 결과:
     * request A result = user-B
     * request B result = user-B
     *
     * RequestStateService는 Spring 기본 scope인 singleton Bean이므로
     * 여러 요청이 동일한 객체를 공유한다.
     *
     * currentUser를 Bean의 필드에 저장하면
     * 서로 다른 요청 Thread가 같은 필드를 동시에 수정하게 된다.
     *
     * 실행 흐름 예시:
     *
     * 1. request A -> currentUser = "user-A"
     * 2. request B -> currentUser = "user-B"
     * 3. request A가 다시 currentUser를 읽음
     * 4. 이미 "user-B"로 덮어써져 잘못된 결과 반환
     *
     * 핵심:
     *
     * 요청마다 달라지는 상태를 singleton Bean의 필드에 저장하면 안 된다.
     * 이런 Bean은 가능한 stateless하게 유지해야 한다.
     */
    @Test
    void singletonRequestStateTest() throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(2);

        executor.submit(() -> {
            String result = requestStateService.process("user-A");
            System.out.println("request A result = " + result);
            latch.countDown();
        });

        executor.submit(() -> {
            String result = requestStateService.process("user-B");
            System.out.println("request B result = " + result);
            latch.countDown();
        });

        latch.await();
        executor.shutdown();
    }

    /*
     * Singleton Bean에서 로컬 변수 사용 확인
     *
     * 실행 결과:
     * request A result = user-A
     * request B result = user-B
     *
     * Service Bean 자체는 singleton으로 공유되지만
     * 메서드 내부의 로컬 변수는 각 호출마다 별도로 생성된다.
     *
     * 따라서 서로 다른 Thread가 동시에 같은 메서드를 호출하더라도
     * 각 호출의 currentUser는 서로 독립적이다.
     *
     * 핵심:
     *
     * 1. singleton Bean의 필드는 여러 요청이 공유함
     * 2. 메서드의 로컬 변수는 호출마다 분리됨
     * 3. 요청별 상태는 가능하면 Bean 필드가 아니라
     *    메서드 파라미터나 로컬 변수로 처리해야 함
     */
    @Test
    void localVariableRequestStateTest() throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(2);

        executor.submit(() -> {
            String result = requestStateService.processWithLocalVariable("user-A");
            System.out.println("request A result = " + result);
            latch.countDown();
        });

        executor.submit(() -> {
            String result = requestStateService.processWithLocalVariable("user-B");
            System.out.println("request B result = " + result);
            latch.countDown();
        });

        latch.await();
        executor.shutdown();
    }
}