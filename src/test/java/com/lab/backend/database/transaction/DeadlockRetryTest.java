package com.lab.backend.database.transaction;

import com.lab.backend.database.deadlock.DeadlockRetryService;
import com.lab.backend.database.deadlock.DeadlockService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class DeadlockRetryTest {

    /*
     * Deadlock Retry 단위 테스트
     *
     * 1번째 transfer 호출:
     * CannotAcquireLockException 발생
     *
     * DeadlockRetryService에서 예외를 catch하고 재시도
     *
     * 2번째 transfer 호출:
     * 정상 성공
     *
     * 결과:
     * transfer() 총 2회 호출
     * 테스트 성공
     *
     * 핵심:
     *
     * Deadlock 발생 시 실패한 SQL 한 줄만 다시 실행하는 것이 아니라,
     * 기존 Transaction이 rollback된 뒤
     * 비즈니스 Transaction 전체를 새로 실행해야 한다.
     *
     * DeadlockRetryService는 Transaction 바깥에서 retry를 담당하고,
     * DeadlockService.transfer()는 매 호출마다
     * 새로운 Transaction 경계를 만든다.
     */
    @Test
    void retryWhenDeadlockOccurs() {
        DeadlockService deadlockService = mock(DeadlockService.class);

        DeadlockRetryService deadlockRetryService =
                new DeadlockRetryService(deadlockService);

        doThrow(new CannotAcquireLockException("deadlock"))
                .doNothing()
                .when(deadlockService)
                .transfer(1L, 2L, 100);

        deadlockRetryService.transferWithRetry(1L, 2L, 100);

        verify(deadlockService, times(2))
                .transfer(1L, 2L, 100);
    }
    /*
     * Deadlock Retry 최대 횟수 초과 테스트
     *
     * 모든 transfer 호출에서
     * CannotAcquireLockException 발생
     *
     * 1회차 실패
     * -> retry
     *
     * 2회차 실패
     * -> retry
     *
     * 3회차 실패
     * -> maxRetry 도달
     * -> CannotAcquireLockException 다시 throw
     *
     * 결과:
     * transfer() 총 3회 호출
     * assertThrows 통과
     *
     * 핵심:
     *
     * Deadlock retry는 무한 반복하면 안 된다.
     *
     * 최대 재시도 횟수를 제한하고,
     * 끝까지 실패하면 상위 계층으로 예외를 전달해야 한다.
     */
    @Test
    void throwExceptionWhenMaxRetryExceeded() {
        DeadlockService deadlockService = mock(DeadlockService.class);

        DeadlockRetryService deadlockRetryService =
                new DeadlockRetryService(deadlockService);

        doThrow(new CannotAcquireLockException("deadlock"))
                .when(deadlockService)
                .transfer(1L, 2L, 100);

        assertThrows(
                CannotAcquireLockException.class,
                () -> deadlockRetryService.transferWithRetry(1L, 2L, 100)
        );

        verify(deadlockService, times(3))
                .transfer(1L, 2L, 100);
    }

    @Test
    void retryWhenDeadlockOccursBackoff() {
        DeadlockService deadlockService = mock(DeadlockService.class);

        DeadlockRetryService deadlockRetryService =
                new DeadlockRetryService(deadlockService);

        doThrow(new CannotAcquireLockException("deadlock"))
                .doNothing()
                .when(deadlockService)
                .transfer(1L, 2L, 100);

        deadlockRetryService.transferWithRetry(1L, 2L, 100);

        verify(deadlockService, times(2))
                .transfer(1L, 2L, 100);
    }
}