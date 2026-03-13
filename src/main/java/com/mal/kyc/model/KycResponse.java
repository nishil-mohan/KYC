package com.mal.kyc.model;

import java.util.ArrayList;
import java.util.List;

public class KycResponse {
    private String customerId;
    private VerificationStatus status;
    private DocumentVerificationResponse documentVerification;
    private BiometricResponse biometricVerification;
    private AddressVerificationResponse addressVerification;
    private SanctionsCheckResponse sanctionsCheck;
    private List<String> errors;
    private String message;

    public KycResponse() {
        this.errors = new ArrayList<>();
    }

    public KycResponse(String customerId, VerificationStatus status) {
        this.customerId = customerId;
        this.status = status;
        this.errors = new ArrayList<>();
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public VerificationStatus getStatus() {
        return status;
    }

    public void setStatus(VerificationStatus status) {
        this.status = status;
    }

    public DocumentVerificationResponse getDocumentVerification() {
        return documentVerification;
    }

    public void setDocumentVerification(DocumentVerificationResponse documentVerification) {
        this.documentVerification = documentVerification;
    }

    public BiometricResponse getBiometricVerification() {
        return biometricVerification;
    }

    public void setBiometricVerification(BiometricResponse biometricVerification) {
        this.biometricVerification = biometricVerification;
    }

    public AddressVerificationResponse getAddressVerification() {
        return addressVerification;
    }

    public void setAddressVerification(AddressVerificationResponse addressVerification) {
        this.addressVerification = addressVerification;
    }

    public SanctionsCheckResponse getSanctionsCheck() {
        return sanctionsCheck;
    }

    public void setSanctionsCheck(SanctionsCheckResponse sanctionsCheck) {
        this.sanctionsCheck = sanctionsCheck;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void setErrors(List<String> errors) {
        this.errors = errors;
    }

    public void addError(String error) {
        this.errors.add(error);
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
