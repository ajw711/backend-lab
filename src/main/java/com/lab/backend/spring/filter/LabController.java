package com.lab.backend.spring.filter;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/lab")
public class LabController {

    private final LabService labService;

    @GetMapping("/flow")
    public String flow() {
        System.out.println("3. Controller");
        labService.work();
        return "ok";
    }
}
