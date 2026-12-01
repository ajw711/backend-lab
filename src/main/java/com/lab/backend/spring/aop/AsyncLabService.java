package com.lab.backend.spring.aop;

import com.lab.backend.spring.transaction.TransactionSampleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
public class AsyncLabService {

    private final TransactionSampleRepository repository;

    /*
     * @Async 실행 Thread 확인
     *
     * 결과:
     * caller thread = Test worker
     * async thread  = task-1
     *
     * @Async 메서드는 호출한 Thread에서 그대로 실행되지 않고
     * Spring이 관리하는 별도의 Executor Thread에서 실행된다.
     *
     * 호출자는 비동기 작업이 끝날 때까지 기다리지 않고
     * 메서드 호출 이후의 코드를 계속 진행할 수 있다.
     *
     * 핵심:
     * @Async
     * -> 호출 Thread와 실행 Thread가 분리됨
     * -> 실제 작업은 별도 Executor에서 수행됨
     */
    @Async
    public void asyncMethod() {
        System.out.println(
                "async thread = " + Thread.currentThread().getName()
        );
    }

    /*
     * ThreadPoolTaskExecutor 동작 확인
     *
     * 설정:
     * corePoolSize = 2
     * maxPoolSize = 4
     * queueCapacity = 2
     *
     * 실행 결과:
     * task 0,1 -> core Thread에서 실행
     * task 2,3 -> queue에서 대기
     * task 4,5 -> queue가 가득 찬 뒤 추가 Thread가 생성되어 실행
     *
     * 이후 실행 중인 작업이 끝나자
     * queue에 있던 task 2,3이 실행되었다.
     *
     * 핵심 처리 순서:
     *
     * 1. corePoolSize까지 Thread 생성
     * 2. core Thread가 모두 사용 중이면 queue에 적재
     * 3. queue까지 가득 차면 maxPoolSize까지 Thread 추가 생성
     * 4. maxPoolSize와 queue가 모두 가득 차면 reject 발생 가능
     *
     * 동시 실행이므로 로그 출력 순서는 보장되지 않는다.
     */
    @Async("labExecutor")
    public void asyncPoolTest(int taskId) {
        System.out.println(
                "start task=" + taskId +
                        ", thread=" + Thread.currentThread().getName()
        );

        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }

        System.out.println(
                "end task=" + taskId +
                        ", thread=" + Thread.currentThread().getName()
        );
    }

    /*
     * @Async + CompletableFuture 결과/예외 처리 확인
     *
     * 실행:
     * taskId = 1 -> 정상 처리
     * taskId = 2 -> RuntimeException 발생
     *
     * CompletableFuture<String>
     * -> 비동기 작업의 상태와 String 결과를 표현하는 객체
     *
     * taskId == 2
     * -> 비동기 작업 실패 상황을 확인하기 위해 예외 발생
     *
     * CompletableFuture.completedFuture(...)
     * -> 이미 완료된 결과를 CompletableFuture 형태로 반환
     * -> 정상 처리 시 "result-{taskId}" 반환
     *
     * 핵심:
     *
     * 1. @Async("labExecutor")로 별도 Thread에서 메서드 실행
     * 2. 정상 완료되면 CompletableFuture에 결과가 전달됨
     * 3. 예외가 발생하면 CompletableFuture가 실패 상태가 됨
     * 4. 호출 측에서 thenAccept(), exceptionally() 등으로
     *    성공 결과와 예외를 각각 처리할 수 있음
     */
    @Async("labExecutor")
    public CompletableFuture<String> asyncResult(int taskId) {
        if (taskId == 2) {
            throw new RuntimeException("task fail: " + taskId);
        }

        return CompletableFuture.completedFuture(
                "result-" + taskId
        );
    }

    /*
     * @Async와 Transaction 전파 확인
     *
     * 실행 결과:
     * caller thread = Test worker, transaction active = true
     * async thread = lab-1, transaction active = false
     *
     * 테스트 메서드에는 @Transactional이 적용되어 있으므로
     * 호출 Thread(Test worker)에는 Transaction이 존재한다.
     *
     * 하지만 @Async 메서드는 별도 Thread(lab-1)에서 실행된다.
     * Spring Transaction은 Thread 단위로 관리되기 때문에
     * 호출 Thread의 Transaction이 비동기 Thread로 전달되지 않는다.
     *
     * 핵심:
     *
     * 1. 호출 Thread에는 Transaction이 존재
     * 2. @Async 호출 시 별도 Thread에서 실행
     * 3. 기존 Transaction Context는 새 Thread로 전파되지 않음
     * 4. 따라서 Async Thread에서는 Transaction이 없는 상태로 실행됨
     */
    @Async("labExecutor")
    public CompletableFuture<Void> asyncCheckTransaction() {

        boolean active =
                TransactionSynchronizationManager.isActualTransactionActive();

        System.out.println(
                "async thread = " + Thread.currentThread().getName()
                        + ", transaction active = " + active
        );

        return CompletableFuture.completedFuture(null);
    }

    /*
     * @Async 메서드에 @Transactional 적용 확인
     *
     * 실행 결과:
     * caller thread = Test worker, transaction active = true
     * async thread = lab-1, transaction active = true
     *
     * 호출 Thread와 Async Thread 모두 Transaction이 존재하지만
     * 같은 Transaction을 공유하는 것은 아니다.
     *
     * @Async는 별도 Thread에서 실행되므로
     * 호출 Thread의 기존 Transaction은 전달되지 않는다.
     *
     * 대신 Async 메서드 자체에 @Transactional이 적용되어 있기 때문에
     * Async Thread에서 새로운 Transaction이 시작된다.
     *
     * 핵심:
     *
     * 1. 호출 Thread -> Transaction A
     * 2. @Async 호출 -> 별도 Thread로 전환
     * 3. Transaction A는 Async Thread로 전파되지 않음
     * 4. Async 메서드의 @Transactional에 의해
     *    별도의 Transaction B가 새로 시작됨
     *
     * 따라서 두 Transaction의 commit/rollback은 서로 독립적이다.
     */
    @Async("labExecutor")
    @Transactional
    public CompletableFuture<Void> asyncCheckTransaction2() {

        boolean active =
                TransactionSynchronizationManager.isActualTransactionActive();

        System.out.println(
                "async thread = " + Thread.currentThread().getName()
                        + ", transaction active = " + active
        );

        return CompletableFuture.completedFuture(null);
    }

    /*
     * @Async void 메서드의 예외 처리 확인
     *
     * 실행 결과:
     * caller continue
     * 이후 lab-1 Thread에서 RuntimeException 발생
     *
     * 호출 Thread는 @Async 메서드를 호출한 뒤
     * 실제 작업 완료를 기다리지 않고 바로 다음 코드를 실행한다.
     *
     * 실제 메서드는 별도 Thread에서 실행되므로
     * 그 안에서 발생한 예외는 호출 Thread의 try-catch로 잡을 수 없다.
     *
     * void 반환형의 @Async 메서드에서 발생한 예외는
     * 호출자에게 반환되지 않으며,
     * 기본적으로 AsyncUncaughtExceptionHandler를 통해 처리된다.
     *
     * 핵심:
     *
     * 1. 호출 Thread와 실행 Thread가 다름
     * 2. 예외는 Async Thread에서 발생
     * 3. 호출자의 try-catch로 잡을 수 없음
     * 4. 결과/예외를 호출 측에서 다뤄야 한다면
     *    CompletableFuture 같은 반환형을 사용하는 편이 적합함
     */
    @Async("labExecutor")
    public void asyncVoidFail() {
        throw new RuntimeException("async void fail");
    }
}
