package com.lab.backend.spring.transaction;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OuterTransactionService {

    private final TransactionSampleRepository repository;
    private final InnerTransactionService innerTransactionService;


    @Transactional
    public void outerRequired() {
        repository.save(new TransactionSample("outer"));

        innerTransactionService.innerRequired();
    }

    @Transactional
    public void outerRequiredFail() {
        repository.save(new TransactionSample("outer"));

        innerTransactionService.innerRequiredFail();
    }

    @Transactional
    public void outerRequiresNewFail() {
        repository.save(new TransactionSample("outer"));

        innerTransactionService.innerRequiresNew();

        throw new RuntimeException("outer fail");
    }

    @Transactional
    public void outerCatchInnerException() {
        repository.save(new TransactionSample("outer-before"));

        try {
            innerTransactionService.innerRequiredFailForRollbackOnly();
        } catch (RuntimeException e) {
            System.out.println("outer catch: " + e.getMessage());
        }

        repository.save(new TransactionSample("outer-after"));

        System.out.println("outer method end");
    }

}
