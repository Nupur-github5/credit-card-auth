package com.oist.cardauth.gateway;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Slf4j
@Component
public class RequestIdGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(GatewayConstants.REQUEST_ID_HEADER);
        String requestId = StringUtils.hasText(incoming) ? incoming : UUID.randomUUID().toString();
        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(GatewayConstants.REQUEST_ID_HEADER, requestId)
                .build();
        ServerWebExchange mutated = exchange.mutate().request(request).build();
        mutated.getAttributes().put(GatewayConstants.REQUEST_ID_ATTR, requestId);
        mutated.getResponse().getHeaders().set(GatewayConstants.REQUEST_ID_HEADER, requestId);
        long start = System.nanoTime();
        String method = request.getMethod().name();
        String path = request.getURI().getRawPath();
        return chain.filter(mutated).doFinally(signal -> {
            long tookMs = (System.nanoTime() - start) / 1_000_000;
            MDC.put(GatewayConstants.REQUEST_ID_ATTR, requestId);
            try {
                log.info("{} {} status={} total={}ms", method, path, mutated.getResponse().getStatusCode(), tookMs);
            } finally {
                MDC.remove(GatewayConstants.REQUEST_ID_ATTR);
            }
        });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
