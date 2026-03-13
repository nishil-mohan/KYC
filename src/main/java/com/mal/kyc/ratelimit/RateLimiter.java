package com.mal.kyc.ratelimit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Deque;
import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class RateLimiter {
    private static final Logger logger = LogManager.getLogger(RateLimiter.class);

    private final int maxRequestsPerMinute;
    private final long windowSizeMs;
    private final Map<String, Deque<Long>> serviceRequestTimestamps;

    public RateLimiter(int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.windowSizeMs = 60_000;
        this.serviceRequestTimestamps = new ConcurrentHashMap<>();
        logger.info("RateLimiter initialized with limit: {} requests per minute", maxRequestsPerMinute);
    }

    public synchronized void checkRateLimit(String serviceName) throws RateLimitExceededException {
        long currentTime = System.currentTimeMillis();

        Deque<Long> timestamps = serviceRequestTimestamps.computeIfAbsent(serviceName, k -> new LinkedList<>());

        removeExpiredTimestamps(timestamps, currentTime);

        if (timestamps.size() >= maxRequestsPerMinute) {
            long oldestTimestamp = timestamps.peekFirst();
            long timeUntilReset = windowSizeMs - (currentTime - oldestTimestamp);

            logger.error("Rate limit exceeded for service: {} - {} requests in last minute - Next available in {}ms",
                    serviceName, timestamps.size(), timeUntilReset);

            throw new RateLimitExceededException(
                    serviceName,
                    maxRequestsPerMinute,
                    timestamps.size(),
                    timeUntilReset
            );
        }

        timestamps.addLast(currentTime);

        logger.debug("Rate limit check passed for service: {} - {}/{} requests used",
                serviceName, timestamps.size(), maxRequestsPerMinute);
    }

    private void removeExpiredTimestamps(Deque<Long> timestamps, long currentTime) {
        while (!timestamps.isEmpty() && (currentTime - timestamps.peekFirst()) > windowSizeMs) {
            timestamps.removeFirst();
        }
    }

    public synchronized int getCurrentRequestCount(String serviceName) {
        Deque<Long> timestamps = serviceRequestTimestamps.get(serviceName);
        if (timestamps == null) {
            return 0;
        }

        removeExpiredTimestamps(timestamps, System.currentTimeMillis());
        return timestamps.size();
    }

    public synchronized void resetService(String serviceName) {
        serviceRequestTimestamps.remove(serviceName);
        logger.info("Rate limit counter reset for service: {}", serviceName);
    }

    public synchronized void resetAll() {
        serviceRequestTimestamps.clear();
        logger.info("All rate limit counters reset");
    }

    public int getMaxRequestsPerMinute() {
        return maxRequestsPerMinute;
    }

    public long getWindowSizeMs() {
        return windowSizeMs;
    }
}
