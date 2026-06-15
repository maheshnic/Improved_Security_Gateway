package com.ebg.Security_Gateway.exception;

public class JwtRevokedException extends RuntimeException {
    public JwtRevokedException(String msg) {
        super(msg);
    }
}
