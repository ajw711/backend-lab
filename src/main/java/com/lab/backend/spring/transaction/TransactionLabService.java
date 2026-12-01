package com.lab.backend.spring.transaction;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class TransactionLabService {

    private final TransactionSampleRepository repository;

    @Transactional
    public void commitTest() {
        repository.save(new TransactionSample("commit"));
    }

    @Transactional
    public void rollbackTest() {
        repository.save(new TransactionSample("rollback"));

        throw new RuntimeException("rollback test");
    }

    @Transactional
    public void checkedExceptionTest() throws Exception {
        repository.save(new TransactionSample("checked"));

        throw new Exception("checked exception");
    }

    @Transactional(rollbackFor = Exception.class)
    public void checkedExceptionRollbackTest() throws Exception {
        repository.save(new TransactionSample("checked-rollback"));

        throw new Exception("checked rollback exception");
    }


    @Transactional(readOnly = true)
    public void readOnlyTest() {
        boolean readOnly =
                TransactionSynchronizationManager.isCurrentTransactionReadOnly();

        boolean active =
                TransactionSynchronizationManager.isActualTransactionActive();

        System.out.println("transaction active = " + active);
        System.out.println("readOnly = " + readOnly);
    }

    @Transactional(readOnly = true)
    public void readOnlyDirtyCheckingTest(Long id) {
        TransactionSample sample = repository.findById(id)
                .orElseThrow();

        sample.changeName("changed");
    }
}
