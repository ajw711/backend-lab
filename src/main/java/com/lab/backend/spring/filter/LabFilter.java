package com.lab.backend.spring.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class LabFilter extends OncePerRequestFilter {


//    @Override
//    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
//        System.out.println("1. Filter before");
//
//        filterChain.doFilter(request, response);
//
//        System.out.println("6. Filter after");
//    }
//        @Override
//        protected void doFilterInternal(
//                HttpServletRequest request,
//                HttpServletResponse response,
//                FilterChain filterChain
//        ) throws ServletException, IOException {
//
//            System.out.println("1. Filter before");
//
//            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
//            return;
//        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain filterChain
        ) throws ServletException, IOException {

            System.out.println("1. Filter before");

            filterChain.doFilter(request, response);

            System.out.println("6. Filter after");
        }
}
