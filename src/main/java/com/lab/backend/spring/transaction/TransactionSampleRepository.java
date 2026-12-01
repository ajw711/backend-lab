package com.lab.backend.spring.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionSampleRepository
        extends JpaRepository<TransactionSample, Long> {
}