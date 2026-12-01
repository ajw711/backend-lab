package com.lab.backend.spring.mvc;

import org.springframework.stereotype.Service;

@Service
public class RequestStateService {

    private String currentUser;

    public String process(String user) {
        currentUser = user;

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return currentUser;
    }

    public String processWithLocalVariable(String user) {
        String currentUser = user;

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return currentUser;
    }
}
