package com.ebg.Security_Gateway.exception;

public class JwtInvalidException extends RuntimeException {
    public JwtInvalidException(String msg, Throwable cause) {
        super(msg, cause);
    }
}
