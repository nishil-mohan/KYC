package com.mal.kyc.client;

import com.mal.kyc.exception.KycException;
import com.mal.kyc.model.BiometricRequest;
import com.mal.kyc.model.BiometricResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Duration;

public class BiometricClient {
    private static final Logger logger = LogManager.getLogger(BiometricClient.class);
    private final HttpClientWrapper httpClient;
    private final String baseUrl;
    private static final Duration TIMEOUT = Duration.ofSeconds(8);

    public BiometricClient(String baseUrl, HttpClientWrapper httpClient) {
        this.baseUrl = baseUrl;
        this.httpClient = httpClient;
        logger.info("BiometricClient initialized with baseUrl: {}, timeout: {}s", baseUrl, TIMEOUT.getSeconds());
    }

    public BiometricResponse verify(BiometricRequest request) throws KycException {
        logger.info("Starting biometric verification for customer: {}", request.getCustomerId());
        String url = baseUrl + "/api/v1/face-match";
        try {
            BiometricResponse response = httpClient.post(url, request, BiometricResponse.class, TIMEOUT, "BiometricService");
            logger.info("Biometric verification completed for customer: {}, status: {}, confidence: {}, similarity: {}",
                    request.getCustomerId(), response.getStatus(), response.getConfidence(), response.getSimilarityScore());
            return response;
        } catch (KycException e) {
            logger.error("Biometric verification failed for customer: {}", request.getCustomerId(), e);
            throw e;
        }
    }
}
