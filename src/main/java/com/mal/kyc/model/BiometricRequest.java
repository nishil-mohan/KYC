package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class BiometricRequest {
    @JsonProperty("customer_id")
    private String customerId;

    @JsonProperty("selfie_url")
    private String selfieUrl;

    @JsonProperty("id_photo_url")
    private String idPhotoUrl;

    public BiometricRequest() {
    }

    public BiometricRequest(String customerId, String selfieUrl, String idPhotoUrl) {
        this.customerId = customerId;
        this.selfieUrl = selfieUrl;
        this.idPhotoUrl = idPhotoUrl;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getSelfieUrl() {
        return selfieUrl;
    }

    public void setSelfieUrl(String selfieUrl) {
        this.selfieUrl = selfieUrl;
    }

    public String getIdPhotoUrl() {
        return idPhotoUrl;
    }

    public void setIdPhotoUrl(String idPhotoUrl) {
        this.idPhotoUrl = idPhotoUrl;
    }
}
