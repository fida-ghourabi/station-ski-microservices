package com.example.station.gateway;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

@Component
public class ApiKeyFilter implements GlobalFilter, Ordered {
    private static final String API_KEY_HEADER = "X-API-Key";
    private final byte[] expectedApiKey;

    public ApiKeyFilter(@Value("${station.gateway.api-key}") String expectedApiKey) {
        if (expectedApiKey == null || expectedApiKey.trim().isEmpty()) {
            throw new IllegalArgumentException("La clé d'API de la Gateway doit être configurée");
        }
        this.expectedApiKey = expectedApiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (path.startsWith("/swagger-ui/") || path.startsWith("/v3/api-docs/")
                || path.startsWith("/piste-docs/") || path.equals("/v3/api-docs")
                || path.equals("/swagger-ui.html")) {
            return chain.filter(exchange);
        }

        String providedApiKey = exchange.getRequest().getHeaders().getFirst(API_KEY_HEADER);
        if (providedApiKey != null && MessageDigest.isEqual(
                expectedApiKey, providedApiKey.getBytes(StandardCharsets.UTF_8))) {
            return chain.filter(exchange);
        }

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return response.setComplete();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
