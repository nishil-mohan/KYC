package com.mal.kyc.client;

import com.mal.kyc.exception.KycException;
import com.mal.kyc.model.AddressVerificationRequest;
import com.mal.kyc.model.AddressVerificationResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Duration;

public class AddressVerificationClient {
    private static final Logger logger = LogManager.getLogger(AddressVerificationClient.class);
    private final HttpClientWrapper httpClient;
    private final String baseUrl;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    public AddressVerificationClient(String baseUrl, HttpClientWrapper httpClient) {
        this.baseUrl = baseUrl;
        this.httpClient = httpClient;
        logger.info("AddressVerificationClient initialized with baseUrl: {}, timeout: {}s", baseUrl, TIMEOUT.getSeconds());
    }

    public AddressVerificationResponse verify(AddressVerificationRequest request) throws KycException {
        logger.info("Starting address verification for customer: {}", request.getCustomerId());
        String url = baseUrl + "/api/v1/verify-address";
        try {
            AddressVerificationResponse response = httpClient.post(url, request, AddressVerificationResponse.class, TIMEOUT, "AddressVerificationService");
            logger.info("Address verification completed for customer: {}, status: {}, confidence: {}",
                    request.getCustomerId(), response.getStatus(), response.getConfidence());
            return response;
        } catch (KycException e) {
            logger.error("Address verification failed for customer: {}", request.getCustomerId(), e);
            throw e;
        }
    }
}
