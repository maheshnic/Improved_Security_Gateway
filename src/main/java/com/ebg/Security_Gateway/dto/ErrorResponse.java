package com.ebg.Security_Gateway.dto;

import com.ebg.Security_Gateway.exception.GatewayErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    private boolean status;
    private String errorCode;   // serialized enum code (GW_xxx)
    private String message;
    private long timestamp;

    private String service;     // auto-detected
    private String path;

    /* ---------- Core factory ---------- */

    public static ErrorResponse of(
            GatewayErrorCode code,
            String message,
            String service,
            String path
    ) {
        return ErrorResponse.builder()
                .status(false)
                .errorCode(code.code())
                .message(message)
                .timestamp(Instant.now().toEpochMilli())
                .service(service)
                .path(path)
                .build();
    }

    public static ErrorResponse from(
            GatewayErrorCode code,
            String message,
            String service,
            String path
    ) {
        return of(code, message, service, path);
    }


    /* ---------- Convenience factories ---------- */

    public static ErrorResponse serviceUnavailable(
            String message,
            String service,
            String path
    ) {
        return of(
                GatewayErrorCode.SERVICE_UNAVAILABLE,
                message != null
                        ? message
                        : service + " service is currently unavailable. Please try again later.",
                service,
                path
        );
    }

    public static ErrorResponse badRequest(
            String message,
            String service,
            String path
    ) {
        return of(GatewayErrorCode.BAD_REQUEST, message, service, path);
    }

    public static ErrorResponse forbidden(
            String message,
            String service,
            String path
    ) {
        return of(GatewayErrorCode.FORBIDDEN, message, service, path);
    }

    public static ErrorResponse internal(
            String message,
            String service,
            String path
    ) {
        return of(GatewayErrorCode.INTERNAL_ERROR, message, service, path);
    }
}
