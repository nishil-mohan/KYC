package com.mal.kyc.ratelimit;

import com.mal.kyc.exception.KycException;

public class RateLimitExceededException extends KycException {
    private final String serviceName;
    private final int maxRequests;
    private final int currentRequests;
    private final long retryAfterMs;

    public RateLimitExceededException(String serviceName, int maxRequests, int currentRequests, long retryAfterMs) {
        super(String.format("Rate limit exceeded for %s: %d/%d requests in last minute. Retry after %dms",
                serviceName, currentRequests, maxRequests, retryAfterMs));
        this.serviceName = serviceName;
        this.maxRequests = maxRequests;
        this.currentRequests = currentRequests;
        this.retryAfterMs = retryAfterMs;
    }

    public String getServiceName() {
        return serviceName;
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    public int getCurrentRequests() {
        return currentRequests;
    }

    public long getRetryAfterMs() {
        return retryAfterMs;
    }
}
