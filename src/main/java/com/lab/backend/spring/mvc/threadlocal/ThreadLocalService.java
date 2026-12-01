package com.lab.backend.spring.mvc.threadlocal;

import org.springframework.stereotype.Service;

@Service
public class ThreadLocalService {

    public String getCurrentUser() {
        return RequestContext.get();
    }
}
