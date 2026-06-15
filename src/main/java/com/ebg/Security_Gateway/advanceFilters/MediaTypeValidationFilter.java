package com.ebg.Security_Gateway.advanceFilters;

import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
public class MediaTypeValidationFilter implements GlobalFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        MediaType contentType =
                exchange.getRequest().getHeaders().getContentType();
        log.info("Content-Type: {}", contentType);

        if (contentType != null &&
                !MediaType.APPLICATION_JSON.isCompatibleWith(contentType) &&
                !MediaType.MULTIPART_FORM_DATA.isCompatibleWith(contentType)) {

            exchange.getAttributes().put("ERROR_CODE",
                    GatewayErrorCode.UNSUPPORTED_MEDIA_TYPE);

            exchange.getAttributes().put("ERROR_MESSAGE",
                    "Only application/json or multipart/form-data is supported");

            return Mono.error(new RuntimeException("Unsupported media type"));
        }

        return chain.filter(exchange);
    }
}
