package com.ebg.Security_Gateway.advanceFilters;

import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class PayloadSizeGlobalFilter implements GlobalFilter {

    private static final long MAX_BYTES = 10 * 1024 * 1024; // 10MB

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        long contentLength = exchange.getRequest()
                .getHeaders()
                .getContentLength();

        if (contentLength > MAX_BYTES) {
            exchange.getAttributes().put("ERROR_CODE",
                    GatewayErrorCode.PAYLOAD_TOO_LARGE);

            exchange.getAttributes().put("ERROR_MESSAGE",
                    "Maximum allowed payload is 10MB");

            return Mono.error(new RuntimeException("Payload too large"));
        }

        return chain.filter(exchange);
    }
}

