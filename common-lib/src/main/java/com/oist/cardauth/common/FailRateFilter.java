package com.oist.cardauth.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class FailRateFilter extends OncePerRequestFilter {

    private final int failRate;
    private final ObjectMapper objectMapper;

    public FailRateFilter(@Value("${FAIL_RATE:0}") int failRate, ObjectMapper objectMapper) {
        this.failRate = Math.max(0, Math.min(100, failRate));
        this.objectMapper = objectMapper;
        if (this.failRate > 0) {
            log.warn("FAIL_RATE={}% - simulated failures are enabled", this.failRate);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (failRate > 0 && ThreadLocalRandom.current().nextInt(100) < failRate) {
            log.warn("Simulated failure (FAIL_RATE={}%) for {} {}", failRate, request.getMethod(), request.getRequestURI());
            ErrorResponse body = ErrorResponse.of(HttpStatus.SERVICE_UNAVAILABLE.value(), "SIMULATED_FAILURE",
                    "Simulated failure injected by FAIL_RATE=" + failRate, request.getRequestURI(), MDC.get(RequestIds.MDC_KEY));
            response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), body);
            return;
        }
        chain.doFilter(request, response);
    }
}
