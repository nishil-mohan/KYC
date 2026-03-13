package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class BiometricResponse {
    @JsonProperty("status")
    private String status;

    @JsonProperty("confidence")
    private Integer confidence;

    @JsonProperty("similarity_score")
    private Double similarityScore;

    public BiometricResponse() {
    }

    public BiometricResponse(String status, Integer confidence, Double similarityScore) {
        this.status = status;
        this.confidence = confidence;
        this.similarityScore = similarityScore;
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

    public Double getSimilarityScore() {
        return similarityScore;
    }

    public void setSimilarityScore(Double similarityScore) {
        this.similarityScore = similarityScore;
    }
}
