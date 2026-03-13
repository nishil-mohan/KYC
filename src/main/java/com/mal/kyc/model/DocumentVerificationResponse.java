package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class DocumentVerificationResponse {
    @JsonProperty("status")
    private String status;

    @JsonProperty("confidence")
    private Integer confidence;

    @JsonProperty("reasons")
    private List<String> reasons;

    public DocumentVerificationResponse() {
    }

    public DocumentVerificationResponse(String status, Integer confidence, List<String> reasons) {
        this.status = status;
        this.confidence = confidence;
        this.reasons = reasons;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getConfidence() {
        return confidence;
    }

    public void setConfidence(Integer confidence) {
        this.confidence = confidence;
    }

    public List<String> getReasons() {
        return reasons;
    }

    public void setReasons(List<String> reasons) {
        this.reasons = reasons;
    }
}
