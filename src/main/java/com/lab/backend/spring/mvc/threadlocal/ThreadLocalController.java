package com.lab.backend.spring.mvc.threadlocal;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ThreadLocalController {

    private final ThreadLocalService threadLocalService;

    @GetMapping("/lab/thread-local")
    public String threadLocal(@RequestParam String user) {
        try {
            RequestContext.set(user);

            return threadLocalService.getCurrentUser();
        } finally {
            RequestContext.clear();
        }
    }
}
