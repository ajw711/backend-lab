package com.lab.backend.spring.mvc.exception;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExceptionLabController {

    @GetMapping("/lab/error")
    public String error() {
        throw new IllegalArgumentException("잘못된 요청");
    }
}
