package com.ebg.Security_Gateway.exception;

public class EncryptionKeyNotFoundException extends RuntimeException {
    public EncryptionKeyNotFoundException(String message) {
        super(message);
    }
}
