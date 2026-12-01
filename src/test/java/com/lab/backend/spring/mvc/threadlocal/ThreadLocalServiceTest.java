package com.lab.backend.spring.mvc.threadlocal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
class ThreadLocalServiceTest {

    @Autowired
    MockMvc mockMvc;

    /*
     * ThreadLocal을 이용한 요청별 상태 분리 확인
     *
     * 실행 결과:
     * request A result = user-A
     * request B result = user-B
     *
     * RequestContext의 ThreadLocal 변수는 static이지만
     * 실제 저장되는 값은 Thread마다 별도로 관리된다.
     *
     * 따라서 동시에 여러 요청이 들어와도
     * 각 요청 Thread는 자신의 currentUser 값을 독립적으로 가진다.
     *
     * 핵심:
     *
     * 1. singleton Bean의 일반 필드는 여러 Thread가 공유함
     * 2. ThreadLocal은 Thread별로 값을 따로 저장함
     * 3. 요청별 상태를 여러 계층에서 공유해야 할 때 사용할 수 있음
     * 4. Thread Pool은 Thread를 재사용하므로
     *    사용이 끝나면 반드시 remove()로 정리해야 함
     */
    @Test
    void threadLocalTest() throws InterruptedException {

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(2);

        executor.submit(() -> {
            try {
                String result = mockMvc.perform(
                                get("/lab/thread-local")
                                        .param("user", "user-A")
                        )
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

                System.out.println("request A result = " + result);
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                latch.countDown();
            }
        });

        executor.submit(() -> {
            try {
                String result = mockMvc.perform(
                                get("/lab/thread-local")
                                        .param("user", "user-B")
                        )
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

                System.out.println("request B result = " + result);
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                latch.countDown();
            }
        });

        latch.await();
        executor.shutdown();
    }

    /*
     * ThreadLocal remove() 누락 문제 확인
     *
     * 실행 결과:
     * first result = user-A
     * second result = user-A
     *
     * 첫 번째 작업에서 ThreadLocal에 "user-A"를 저장했고
     * remove()를 호출하지 않았다.
     *
     * ExecutorService는 같은 Thread를 재사용하므로
     * 두 번째 작업이 같은 Thread에서 실행될 때
     * 이전 작업의 ThreadLocal 값이 그대로 남아 있었다.
     *
     * 핵심:
     *
     * 1. ThreadLocal 값은 Thread에 묶여 있음
     * 2. Thread Pool에서는 Thread가 재사용됨
     * 3. remove()하지 않으면 이전 작업의 값이 다음 작업에 남을 수 있음
     * 4. 사용자 정보나 요청 정보가 남으면
     *    다른 요청에서 잘못 참조될 위험이 있음
     *
     * 따라서 ThreadLocal은 사용 후 반드시 remove()로 정리해야 한다.
     */
    @Test
    void threadLocalWithoutRemoveTest() throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(1);

        Future<String> first = executor.submit(() -> {
            RequestContext.set("user-A");
            return RequestContext.get();
        });

        System.out.println("first result = " + first.get());

        Future<String> second = executor.submit(() -> {
            return RequestContext.get();
        });

        System.out.println("second result = " + second.get());

        executor.shutdown();
    }

}