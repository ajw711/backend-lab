package com.lab.backend.database.transaction;

import com.lab.backend.database.deadlock.DeadlockAccountRepository;
import com.lab.backend.database.deadlock.DeadlockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;

@SpringBootTest
public class DeadlockOrderTest {

    @Autowired
    private DeadlockService deadlockService;

    @Autowired
    private DeadlockAccountRepository deadlockAccountRepository;

    /*
     * Spring/JPA Deadlock 재현
     *
     * Thread 1:
     * transfer(1, 2)
     *
     * Thread 2:
     * transfer(2, 1)
     *
     * 각 Transaction은 첫 번째 계좌를
     * PESSIMISTIC_WRITE(FOR UPDATE)로 Lock한 뒤
     * CyclicBarrier에서 대기한다.
     *
     * 두 Thread가 모두 첫 번째 Lock을 획득하면
     * 동시에 두 번째 계좌 Lock을 요청한다.
     *
     * Thread 1:
     * id=1 보유 -> id=2 대기
     *
     * Thread 2:
     * id=2 보유 -> id=1 대기
     *
     * 결과:
     * Deadlock 발생
     *
     * MariaDB:
     * SQLTransactionRollbackException
     *
     * Hibernate:
     * LockAcquisitionException
     *
     * Spring:
     * CannotAcquireLockException
     *
     * CompletableFuture:
     * CompletionException
     *
     * 핵심:
     *
     * Deadlock이 발생하면 DB가 한 Transaction을
     * victim으로 선택해 rollback한다.
     *
     * 애플리케이션에서는 해당 Transaction 전체를
     * 새로운 Transaction으로 재시도할 수 있어야 한다.
     */
    @Test
    void deadlockTest() {
        CyclicBarrier barrier = new CyclicBarrier(2);

        CompletableFuture<Void> future1 = CompletableFuture.runAsync(() ->
                deadlockService.transferForDeadlockTest(1L, 2L, 100, barrier)
        );

        CompletableFuture<Void> future2 = CompletableFuture.runAsync(() ->
                deadlockService.transferForDeadlockTest(2L, 1L, 100, barrier)
        );

        CompletableFuture.allOf(future1, future2).join();
    }
    
}
