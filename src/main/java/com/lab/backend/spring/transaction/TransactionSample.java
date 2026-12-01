package com.lab.backend.spring.transaction;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;

@Entity
@Getter
public class TransactionSample {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    protected TransactionSample() {
    }

    public TransactionSample(String name) {
        this.name = name;
    }

    public void changeName(String name) {
        this.name = name;
    }
}