package com.ebg.Security_Gateway.exception;

import org.springframework.http.HttpStatus;

public enum GatewayErrorCode {

    BAD_REQUEST("GW_400", HttpStatus.BAD_REQUEST, "Bad request"),
    UNAUTHORIZED("GW_401", HttpStatus.UNAUTHORIZED, "Unauthorized"),
    FORBIDDEN("GW_403", HttpStatus.FORBIDDEN, "Access denied"),
    NOT_FOUND("GW_404", HttpStatus.NOT_FOUND, "Resource not found"),

    SERVICE_UNAVAILABLE("GW_503", HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable"),
    TIMEOUT("GW_504", HttpStatus.GATEWAY_TIMEOUT, "Gateway timeout"),
    INTERNAL_ERROR("GW_500", HttpStatus.INTERNAL_SERVER_ERROR, "Internal gateway error"),

    AUTH_TOKEN_INVALID("GW_401_TOKEN", HttpStatus.UNAUTHORIZED, "Invalid authentication token"),
    AUTH_TOKEN_EXPIRED("GW_401_EXPIRED", HttpStatus.UNAUTHORIZED, "Authentication token expired"),

    DECRYPTION_FAILED("GW_400_DECRYPT", HttpStatus.BAD_REQUEST, "Request decryption failed"),
    ENCRYPTION_FAILED("GW_500_ENCRYPT", HttpStatus.INTERNAL_SERVER_ERROR, "Response encryption failed"),

//    Payload size / format violations
    PAYLOAD_TOO_LARGE("GW_413", HttpStatus.PAYLOAD_TOO_LARGE, "Payload too large"),
    UNSUPPORTED_MEDIA_TYPE("GW_415", HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"),

//    Request validation errors
    INVALID_REQUEST("GW_400_INVALID", HttpStatus.BAD_REQUEST, "Invalid request"),
    MISSING_REQUIRED_HEADER("GW_400_HEADER", HttpStatus.BAD_REQUEST, "Missing required header"),

//    Security policy violations
    IP_BLOCKED("GW_403_IP", HttpStatus.FORBIDDEN, "IP address blocked"),
    SUSPICIOUS_ACTIVITY("GW_403_SUSPICIOUS", HttpStatus.FORBIDDEN, "Suspicious activity detected");


    private final String code;
    private final HttpStatus httpStatus;
    private final String defaultMessage;

    GatewayErrorCode(String code, HttpStatus httpStatus, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public String code() {
        return code;
    }

    public HttpStatus status() {
        return httpStatus;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}


