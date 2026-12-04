package com.oist.cardauth.common;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class RequestIdFeignInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        String requestId = MDC.get(RequestIds.MDC_KEY);
        if (requestId != null) {
            template.header(RequestIds.HEADER, requestId);
        }
    }
}
