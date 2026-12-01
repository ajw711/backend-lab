package com.lab.backend.spring.transaction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class InnerTransactionServiceTest {

    @Autowired
    private OuterTransactionService outerTransactionService;

    @Autowired
    private TransactionSampleRepository transactionSampleRepository;

    @Test
    void requiredTest() {
        outerTransactionService.outerRequired();

        System.out.println(
                "count = " + transactionSampleRepository.count()
        );
    }

    @Test
    void requiredRollbackTest() {
        long before = transactionSampleRepository.count();

        try {
            outerTransactionService.outerRequiredFail();
        } catch (RuntimeException e) {
            System.out.println("exception: " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }

    @Test
    void requiresNewTest() {
        long before = transactionSampleRepository.count();

        try {
            outerTransactionService.outerRequiresNewFail();
        } catch (RuntimeException e) {
            System.out.println("exception: " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }

    @Test
    void unexpectedRollbackTest() {
        long before = transactionSampleRepository.count();

        try {
            outerTransactionService.outerCatchInnerException();
        } catch (Exception e) {
            System.out.println("final exception = " + e.getClass().getSimpleName());
            System.out.println("message = " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }
}