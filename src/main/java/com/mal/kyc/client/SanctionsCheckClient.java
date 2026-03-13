package com.mal.kyc.client;

import com.mal.kyc.exception.KycException;
import com.mal.kyc.model.SanctionsCheckRequest;
import com.mal.kyc.model.SanctionsCheckResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Duration;

public class SanctionsCheckClient {
    private static final Logger logger = LogManager.getLogger(SanctionsCheckClient.class);
    private final HttpClientWrapper httpClient;
    private final String baseUrl;
    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    public SanctionsCheckClient(String baseUrl, HttpClientWrapper httpClient) {
        this.baseUrl = baseUrl;
        this.httpClient = httpClient;
        logger.info("SanctionsCheckClient initialized with baseUrl: {}, timeout: {}s (CRITICAL SERVICE)", baseUrl, TIMEOUT.getSeconds());
    }

    public SanctionsCheckResponse check(SanctionsCheckRequest request) throws KycException {
        logger.warn("CRITICAL: Starting sanctions check for customer: {} ({})", request.getFullName(), request.getCustomerId());
        String url = baseUrl + "/api/v1/check-sanctions";
        try {
            SanctionsCheckResponse response = httpClient.post(url, request, SanctionsCheckResponse.class, TIMEOUT, "SanctionsScreeningService");
            if ("HIT".equalsIgnoreCase(response.getStatus())) {
                logger.error("CRITICAL: Sanctions HIT detected for customer: {} ({}), matches: {}",
                        request.getFullName(), request.getCustomerId(), response.getMatchCount());
            } else {
                logger.info("Sanctions check CLEAR for customer: {} ({})", request.getFullName(), request.getCustomerId());
            }
            return response;
        } catch (KycException e) {
            logger.error("CRITICAL: Sanctions check failed for customer: {} ({})", request.getFullName(), request.getCustomerId(), e);
            throw e;
        }
    }
}
