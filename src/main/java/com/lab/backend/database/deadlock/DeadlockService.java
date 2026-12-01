package com.lab.backend.database.deadlock;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.CyclicBarrier;

@Service
@RequiredArgsConstructor
public class DeadlockService {

    private final DeadlockAccountRepository deadlockAccountRepository;

    @Transactional
    public void transfer(Long fromId, Long toId, int amount) {
        DeadlockAccount from = deadlockAccountRepository
                .findByIdForUpdate(fromId)
                .orElseThrow();

        DeadlockAccount to = deadlockAccountRepository
                .findByIdForUpdate(toId)
                .orElseThrow();

        from.withdraw(amount);
        to.deposit(amount);
    }

    @Transactional
    public void transferForDeadlockTest(
            Long fromId,
            Long toId,
            int amount,
            CyclicBarrier barrier
    ) {
        DeadlockAccount from = deadlockAccountRepository
                .findByIdForUpdate(fromId)
                .orElseThrow();

        try {
            barrier.await();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        DeadlockAccount to = deadlockAccountRepository
                .findByIdForUpdate(toId)
                .orElseThrow();

        from.withdraw(amount);
        to.deposit(amount);
    }
}