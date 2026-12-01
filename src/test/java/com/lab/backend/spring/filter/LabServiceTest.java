package com.lab.backend.spring.filter;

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
class LabServiceTest {

    @Autowired
    MockMvc mockMvc;

    /*
     * Web 요청 처리 흐름 확인
     *
     * 실행 결과:
     * 1. Filter before
     * 2. Interceptor preHandle
     * 3. Controller
     * 4. Service
     * 5. Interceptor afterCompletion
     * 6. Filter after
     *
     * 핵심 흐름:
     *
     * 요청 진입
     * -> Filter
     * -> Interceptor
     * -> Controller
     * -> Service
     * -> Controller 응답 반환
     * -> Interceptor afterCompletion
     * -> Filter 종료
     *
     * Filter는 Servlet 레벨에서 요청/응답 전체를 감싸고,
     * Interceptor는 Spring MVC의 Handler 실행 전후에 동작한다.
     */
    @Test
    void requestFlowTest() throws Exception {
        mockMvc.perform(
                        get("/lab/flow")
                )
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    /*
     * Interceptor 요청 차단 확인
     *
     * 실행 결과:
     * 1. Filter before
     * 2. Interceptor preHandle
     * 6. Filter after
     *
     * preHandle()에서 false를 반환하면
     * 이후 Handler 실행이 중단된다.
     *
     * 따라서:
     * - Controller 실행 안 됨
     * - Service 실행 안 됨
     * - afterCompletion도 실행 안 됨
     *
     * Filter는 요청 전체를 감싸고 있으므로
     * Interceptor에서 요청을 차단해도
     * Filter after는 다시 실행된다.
     *
     * 핵심:
     *
     * Interceptor의 preHandle()은
     * Controller 진입 전에 요청을 검사하고
     * 필요하면 요청 처리를 중단할 수 있다.
     */
    @Test
    void interceptorBlockTest() throws Exception {
        mockMvc.perform(get("/lab/flow"))
                .andExpect(status().isForbidden());
    }

    /*
     * Filter 요청 차단 확인
     *
     * 실행 결과:
     * 1. Filter before
     *
     * Filter에서 filterChain.doFilter(...)를 호출하지 않으면
     * 요청이 다음 처리 단계로 전달되지 않는다.
     *
     * 따라서:
     * - Interceptor 실행 안 됨
     * - Controller 실행 안 됨
     * - Service 실행 안 됨
     *
     * 핵심:
     *
     * Filter는 Spring MVC보다 앞단에서 동작하므로
     * Filter 단계에서 요청 자체를 차단할 수 있다.
     */
    @Test
    void filterBlockTest() throws Exception {
        mockMvc.perform(get("/lab/flow"))
                .andExpect(status().isForbidden());
    }
}