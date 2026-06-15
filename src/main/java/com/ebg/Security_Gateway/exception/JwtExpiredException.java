package com.ebg.Security_Gateway.exception;

public class JwtExpiredException extends RuntimeException {
    public JwtExpiredException(String msg, Throwable cause) {
        super(msg, cause);
    }
}
