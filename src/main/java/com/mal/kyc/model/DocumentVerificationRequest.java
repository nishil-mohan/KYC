package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class DocumentVerificationRequest {
    @JsonProperty("customer_id")
    private String customerId;

    @JsonProperty("document_type")
    private String documentType;

    @JsonProperty("document_number")
    private String documentNumber;

    @JsonProperty("expiry_date")
    private String expiryDate;

    @JsonProperty("document_image_url")
    private String documentImageUrl;

    public DocumentVerificationRequest() {
    }

    public DocumentVerificationRequest(String customerId, String documentType, String documentNumber,
                                       String expiryDate, String documentImageUrl) {
        this.customerId = customerId;
        this.documentType = documentType;
        this.documentNumber = documentNumber;
        this.expiryDate = expiryDate;
        this.documentImageUrl = documentImageUrl;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getDocumentType() {
        return documentType;
    }

    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(String expiryDate) {
        this.expiryDate = expiryDate;
    }

    public String getDocumentImageUrl() {
        return documentImageUrl;
    }

    public void setDocumentImageUrl(String documentImageUrl) {
        this.documentImageUrl = documentImageUrl;
    }
}
