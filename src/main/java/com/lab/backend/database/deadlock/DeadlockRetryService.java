package com.lab.backend.database.deadlock;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeadlockRetryService {

    private final DeadlockService deadlockService;

    public void transferWithRetry(
            Long fromId,
            Long toId,
            int amount
    ) {
        int maxRetry = 3;

        for (int attempt = 1; attempt <= maxRetry; attempt++) {
            try {
                deadlockService.transfer(fromId, toId, amount);
                return;
            } catch (CannotAcquireLockException e) {
                if (attempt == maxRetry) {
                    throw e;
                }

                long backoffMillis = attempt * 100L;

                System.out.println(
                        "deadlock retry attempt = " + attempt
                                + ", backoff = " + backoffMillis + "ms"
                );

                try {
                    Thread.sleep(backoffMillis);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(interruptedException);
                }
            }
        }
    }
}
