package com.ebg.Security_Gateway.util;

import com.ebg.Security_Gateway.dto.ErrorResponse;
import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import com.ebg.Security_Gateway.exception.ServiceErrorMessageResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.handler.timeout.ReadTimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.PrematureCloseException;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.TimeoutException;

@Slf4j
@Component
@RequiredArgsConstructor
@Order(-2)
public class GlobalErrorHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ServiceErrorMessageResolver serviceMessageResolver;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {

        // ✅ SAFETY GUARD
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        GatewayErrorCode errorCode = resolveErrorCode(exchange, ex);

        String service = resolveService(exchange);
        String path = exchange.getRequest().getPath().value();
        String message = resolveMessage(exchange, errorCode, service);

        ErrorResponse response = ErrorResponse.from(
                errorCode,
                message,
                service,
                path
        );

        exchange.getAttributes().put("ERROR_CODE", errorCode);

        if (errorCode.name().startsWith("AUTH_")
                || errorCode == GatewayErrorCode.UNAUTHORIZED
                || errorCode == GatewayErrorCode.FORBIDDEN) {
            log.warn("Gateway Auth Error [{}][{}]: {}", service, errorCode.code(), message);
        } else {
            log.error("Gateway Error [{}][{}]: {}", service, errorCode.code(), message, ex);
        }

        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(response);
        } catch (Exception e) {
            body = fallback();
        }

        exchange.getResponse().setStatusCode(errorCode.status());
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        return exchange.getResponse()
                .writeWith(Mono.just(exchange.getResponse()
                        .bufferFactory()
                        .wrap(body)));
    }

    /* ===================================================== */

    private GatewayErrorCode resolveErrorCode(ServerWebExchange exchange, Throwable ex) {

        GatewayErrorCode authCode =
                exchange.getAttribute("AUTH_ERROR_CODE");

        if (ex instanceof NotFoundException nf) {
            nf.getMessage();
            if (nf.getMessage().contains("Unable to find instance")) {
                return GatewayErrorCode.SERVICE_UNAVAILABLE;
            }
            return GatewayErrorCode.NOT_FOUND;
        }

        if (ex instanceof TimeoutException || ex instanceof ReadTimeoutException) {
            return GatewayErrorCode.TIMEOUT;
        }

        if (isServiceUnavailable(ex)) {
            return GatewayErrorCode.SERVICE_UNAVAILABLE;
        }

        if (authCode != null) {
            return authCode;
        }

        if (exchange.getAttribute("DECRYPTION_ERROR") != null) {
            return GatewayErrorCode.DECRYPTION_FAILED;
        }

        if (exchange.getAttribute("ENCRYPTION_ERROR") != null) {
            return GatewayErrorCode.ENCRYPTION_FAILED;
        }

        return GatewayErrorCode.INTERNAL_ERROR;
    }

    private String resolveMessage(
            ServerWebExchange exchange,
            GatewayErrorCode code,
            String service
    ) {

        return switch (code) {

            case SERVICE_UNAVAILABLE ->
                    serviceMessageResolver.resolve(service);

            case UNAUTHORIZED, AUTH_TOKEN_INVALID, AUTH_TOKEN_EXPIRED, FORBIDDEN ->
                    exchange.getAttribute("AUTH_ERROR") != null
                            ? Objects.requireNonNull(exchange.getAttribute("AUTH_ERROR")).toString()
                            : code.defaultMessage();

            case PAYLOAD_TOO_LARGE, UNSUPPORTED_MEDIA_TYPE,
                 INVALID_REQUEST, MISSING_REQUIRED_HEADER,
                 IP_BLOCKED, SUSPICIOUS_ACTIVITY ->
                    exchange.getAttribute("ERROR_MESSAGE") != null
                            ? Objects.requireNonNull(exchange.getAttribute("ERROR_MESSAGE")).toString()
                            : code.defaultMessage();

            case DECRYPTION_FAILED ->
                    exchange.getAttribute("DECRYPTION_ERROR") != null
                            ? Objects.requireNonNull(exchange.getAttribute("DECRYPTION_ERROR")).toString()
                    : code.defaultMessage();

            case ENCRYPTION_FAILED ->
                    exchange.getAttribute("ENCRYPTION_ERROR") != null
                    ? Objects.requireNonNull(exchange.getAttribute("ENCRYPTION_ERROR")).toString()
                    : code.defaultMessage();

            default ->
                    code.defaultMessage();
        };
    }

    /* ===================================================== */

    private String resolveService(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route != null ? route.getId() : "UNKNOWN-SERVICE";
    }

    private boolean isServiceUnavailable(Throwable ex) {
        return ex instanceof ConnectException
                || ex instanceof PrematureCloseException;
    }


    private byte[] fallback() {
        return ("{\"status\":false,\"errorCode\":\"GW_500\"," +
                "\"message\":\"Error serialization failed\",\"timestamp\":" +
                System.currentTimeMillis() + "}").getBytes(StandardCharsets.UTF_8);
    }
}
