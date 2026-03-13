package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AddressVerificationRequest {
    @JsonProperty("customer_id")
    private String customerId;

    @JsonProperty("address")
    private String address;

    @JsonProperty("proof_type")
    private String proofType;

    @JsonProperty("proof_date")
    private String proofDate;

    @JsonProperty("proof_url")
    private String proofUrl;

    public AddressVerificationRequest() {
    }

    public AddressVerificationRequest(String customerId, String address, String proofType,
                                      String proofDate, String proofUrl) {
        this.customerId = customerId;
        this.address = address;
        this.proofType = proofType;
        this.proofDate = proofDate;
        this.proofUrl = proofUrl;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getProofType() {
        return proofType;
    }

    public void setProofType(String proofType) {
        this.proofType = proofType;
    }

    public String getProofDate() {
        return proofDate;
    }

    public void setProofDate(String proofDate) {
        this.proofDate = proofDate;
    }

    public String getProofUrl() {
        return proofUrl;
    }

    public void setProofUrl(String proofUrl) {
        this.proofUrl = proofUrl;
    }
}
