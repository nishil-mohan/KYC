package com.mal.kyc.exception;

public class KycException extends Exception {
    public KycException(String message) {
        super(message);
    }

    public KycException(String message, Throwable cause) {
        super(message, cause);
    }
}
