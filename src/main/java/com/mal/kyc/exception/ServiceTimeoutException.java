package com.mal.kyc.exception;

public class ServiceTimeoutException extends KycException {
    private final String serviceName;

    public ServiceTimeoutException(String serviceName, String message) {
        super(message);
        this.serviceName = serviceName;
    }

    public ServiceTimeoutException(String serviceName, String message, Throwable cause) {
        super(message, cause);
        this.serviceName = serviceName;
    }

    public String getServiceName() {
        return serviceName;
    }
}
