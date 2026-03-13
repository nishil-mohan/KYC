package com.mal.kyc;

public class ServiceConfig {
    private final String documentServiceUrl;
    private final String biometricServiceUrl;
    private final String addressServiceUrl;
    private final String sanctionsServiceUrl;

    public ServiceConfig(String documentServiceUrl, String biometricServiceUrl,
                         String addressServiceUrl, String sanctionsServiceUrl) {
        this.documentServiceUrl = documentServiceUrl;
        this.biometricServiceUrl = biometricServiceUrl;
        this.addressServiceUrl = addressServiceUrl;
        this.sanctionsServiceUrl = sanctionsServiceUrl;
    }

    public String getDocumentServiceUrl() {
        return documentServiceUrl;
    }

    public String getBiometricServiceUrl() {
        return biometricServiceUrl;
    }

    public String getAddressServiceUrl() {
        return addressServiceUrl;
    }

    public String getSanctionsServiceUrl() {
        return sanctionsServiceUrl;
    }
}
