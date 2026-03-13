package com.mal.kyc.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mal.kyc.exception.KycException;
import com.mal.kyc.exception.ServiceTimeoutException;
import com.mal.kyc.ratelimit.RateLimitExceededException;
import com.mal.kyc.ratelimit.RateLimiter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class HttpClientWrapper {
    private static final Logger logger = LogManager.getLogger(HttpClientWrapper.class);
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_BACKOFF_MS = 1000;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final RateLimiter rateLimiter;

    public HttpClientWrapper() {
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        this.objectMapper = new ObjectMapper();
        this.rateLimiter = new RateLimiter(10);
        logger.info("HttpClientWrapper initialized with max retries: {}, rate limit: {} req/min",
                MAX_RETRIES, rateLimiter.getMaxRequestsPerMinute());
    }

    public <T, R> R post(String url, T requestBody, Class<R> responseClass, Duration timeout, String serviceName)
            throws KycException {
        logger.debug("Starting POST request to {} for service: {}", url, serviceName);

        int attempt = 0;
        KycException lastException = null;

        while (attempt < MAX_RETRIES) {
            attempt++;

            try {
                rateLimiter.checkRateLimit(serviceName);
                logger.debug("Rate limit check passed for service: {} - Current: {}/{}",
                        serviceName, rateLimiter.getCurrentRequestCount(serviceName),
                        rateLimiter.getMaxRequestsPerMinute());
            } catch (RateLimitExceededException e) {
                logger.error("Rate limit exceeded for service: {} - Blocking request", serviceName);
                throw e;
            }

            try {
                logger.debug("Attempt {}/{} for service: {}", attempt, MAX_RETRIES, serviceName);

                String requestJson = objectMapper.writeValueAsString(requestBody);
                logger.trace("Request payload for {}: {}", serviceName, requestJson);

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .timeout(timeout)
                        .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                int statusCode = response.statusCode();

                logger.debug("Service: {} returned status code: {}", serviceName, statusCode);

                if (statusCode >= 200 && statusCode < 300) {
                    logger.info("Service: {} completed successfully on attempt {}", serviceName, attempt);
                    R result = objectMapper.readValue(response.body(), responseClass);
                    return result;
                } else if (statusCode >= 500 && statusCode < 600) {
                    String errorMsg = serviceName + " returned 5xx error (status: " + statusCode + ")";
                    logger.warn("{} - Attempt {}/{}", errorMsg, attempt, MAX_RETRIES);
                    lastException = new KycException(errorMsg + ", body: " + response.body());

                    if (attempt < MAX_RETRIES) {
                        long backoffMs = calculateBackoff(attempt);
                        logger.info("Retrying {} after {} ms due to 5xx error", serviceName, backoffMs);
                        Thread.sleep(backoffMs);
                    }
                } else {
                    String errorMsg = serviceName + " returned status code: " + statusCode;
                    logger.error("{}, body: {}", errorMsg, response.body());
                    throw new KycException(errorMsg + ", body: " + response.body());
                }
            } catch (java.net.http.HttpTimeoutException e) {
                logger.warn("Service: {} timed out on attempt {}/{} after {} seconds",
                        serviceName, attempt, MAX_RETRIES, timeout.getSeconds());
                lastException = new ServiceTimeoutException(serviceName,
                        serviceName + " timed out after " + timeout.getSeconds() + " seconds", e);

                if (attempt < MAX_RETRIES) {
                    long backoffMs = calculateBackoff(attempt);
                    logger.info("Retrying {} after {} ms due to timeout", serviceName, backoffMs);
                    try {
                        Thread.sleep(backoffMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        logger.error("Retry interrupted for service: {}", serviceName);
                        throw lastException;
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Request interrupted for service: {}", serviceName, e);
                throw new KycException(serviceName + " request interrupted", e);
            } catch (Exception e) {
                if (e instanceof KycException) {
                    logger.error("Service: {} failed with KycException: {}", serviceName, e.getMessage());
                    throw (KycException) e;
                }
                logger.error("Service: {} request failed unexpectedly: {}", serviceName, e.getMessage(), e);
                throw new KycException(serviceName + " request failed: " + e.getMessage(), e);
            }
        }

        logger.error("Service: {} failed after {} attempts", serviceName, MAX_RETRIES);
        if (lastException != null) {
            throw lastException;
        }
        throw new KycException(serviceName + " failed after " + MAX_RETRIES + " attempts");
    }

    private long calculateBackoff(int attempt) {
        return INITIAL_BACKOFF_MS * (1L << (attempt - 1));
    }

    public RateLimiter getRateLimiter() {
        return rateLimiter;
    }
}
