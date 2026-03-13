package com.mal.kyc.client;

import com.mal.kyc.exception.KycException;
import com.mal.kyc.model.DocumentVerificationRequest;
import com.mal.kyc.model.DocumentVerificationResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Duration;

public class DocumentVerificationClient {
    private static final Logger logger = LogManager.getLogger(DocumentVerificationClient.class);
    private final HttpClientWrapper httpClient;
    private final String baseUrl;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    public DocumentVerificationClient(String baseUrl, HttpClientWrapper httpClient) {
        this.baseUrl = baseUrl;
        this.httpClient = httpClient;
        logger.info("DocumentVerificationClient initialized with baseUrl: {}, timeout: {}s", baseUrl, TIMEOUT.getSeconds());
    }

    public DocumentVerificationResponse verify(DocumentVerificationRequest request) throws KycException {
        logger.info("Starting document verification for customer: {}", request.getCustomerId());
        String url = baseUrl + "/api/v1/verify-document";
        try {
            DocumentVerificationResponse response = httpClient.post(url, request, DocumentVerificationResponse.class, TIMEOUT, "DocumentVerificationService");
            logger.info("Document verification completed for customer: {}, status: {}, confidence: {}",
                    request.getCustomerId(), response.getStatus(), response.getConfidence());
            return response;
        } catch (KycException e) {
            logger.error("Document verification failed for customer: {}", request.getCustomerId(), e);
            throw e;
        }
    }
}
