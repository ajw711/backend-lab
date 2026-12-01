package com.lab.backend.spring.bean;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ProxySampleService {

    public void outer() {
        System.out.println("outer 실행");
        transactionalMethod();
    }

    @Transactional
    public void transactionalMethod() {
        boolean active = TransactionSynchronizationManager.isActualTransactionActive();
        System.out.println("transactionalMethod 실행");
        System.out.println("transaction active = " + active);
    }
}
