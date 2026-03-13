package com.mal.kyc.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class SanctionsCheckResponse {
    @JsonProperty("status")
    private String status;

    @JsonProperty("match_count")
    private Integer matchCount;

    @JsonProperty("matches")
    private List<String> matches;

    public SanctionsCheckResponse() {
    }

    public SanctionsCheckResponse(String status, Integer matchCount, List<String> matches) {
        this.status = status;
        this.matchCount = matchCount;
        this.matches = matches;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getMatchCount() {
        return matchCount;
    }

    public void setMatchCount(Integer matchCount) {
        this.matchCount = matchCount;
    }

    public List<String> getMatches() {
        return matches;
    }

    public void setMatches(List<String> matches) {
        this.matches = matches;
    }
}
