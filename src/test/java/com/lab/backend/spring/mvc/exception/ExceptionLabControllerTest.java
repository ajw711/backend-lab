package com.lab.backend.spring.mvc.exception;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ExceptionLabControllerTest {

    @Autowired
    MockMvc mockMvc;

    /*
     * @RestControllerAdvice를 이용한 공통 예외 처리 확인
     *
     * 실행 결과:
     * 1. Filter before
     * 2. Interceptor preHandle
     * ControllerAdvice catch = 잘못된 요청
     * 5. Interceptor afterCompletion
     * 6. Filter after
     *
     * Controller에서 IllegalArgumentException이 발생했지만
     * Controller 내부에서 직접 try-catch하지 않았다.
     *
     * @RestControllerAdvice의 @ExceptionHandler가
     * 해당 예외를 공통으로 처리하고
     * HTTP 400 응답으로 변환했다.
     *
     * 핵심:
     *
     * 1. Controller에서 예외 발생
     * 2. @ExceptionHandler가 해당 예외를 처리
     * 3. 공통 에러 응답으로 변환 가능
     * 4. 각 Controller마다 중복된 예외 처리 코드를 작성할 필요가 없음
     */
    @Test
    void controllerAdviceTest() throws Exception {
        mockMvc.perform(get("/lab/error"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("잘못된 요청"));
    }

}