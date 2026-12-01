package com.lab.backend.spring.bean;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class SampleBean {

    private int counter = 0;

    public void increment() {
        counter++;
    }

    public int getCounter() {
        return counter;
    }

    public SampleBean() {
        System.out.println("1. SampleBean constructor");
    }

    @PostConstruct
    public void init() {
        System.out.println("2. SampleBean @PostConstruct");
    }
}
