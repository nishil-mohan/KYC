package com.mal.kyc;

import com.mal.kyc.client.*;
import com.mal.kyc.decision.DecisionEngine;
import com.mal.kyc.exception.KycException;
import com.mal.kyc.model.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class KycVerificationService {
    private static final Logger logger = LogManager.getLogger(KycVerificationService.class);

    private final DocumentVerificationClient documentClient;
    private final BiometricClient biometricClient;
    private final AddressVerificationClient addressClient;
    private final SanctionsCheckClient sanctionsClient;
    private final DecisionEngine decisionEngine;

    public KycVerificationService(ServiceConfig config) {
        logger.info("Initializing KycVerificationService");
        HttpClientWrapper httpClient = new HttpClientWrapper();
        this.documentClient = new DocumentVerificationClient(config.getDocumentServiceUrl(), httpClient);
        this.biometricClient = new BiometricClient(config.getBiometricServiceUrl(), httpClient);
        this.addressClient = new AddressVerificationClient(config.getAddressServiceUrl(), httpClient);
        this.sanctionsClient = new SanctionsCheckClient(config.getSanctionsServiceUrl(), httpClient);
        this.decisionEngine = new DecisionEngine();
        logger.info("KycVerificationService initialized successfully");
    }

    public KycResponse verify(KycRequest request) {
        logger.info("========================================");
        logger.info("Starting KYC verification for customer: {} ({})", request.getFullName(), request.getCustomerId());
        logger.info("========================================");

        KycResponse response = new KycResponse();
        response.setCustomerId(request.getCustomerId());

        long startTime = System.currentTimeMillis();

        try {
            verifyDocument(request, response);
            verifyBiometric(request, response);
            verifyAddress(request, response);
            verifySanctions(request, response);

            VerificationStatus status = decisionEngine.determineStatus(response);
            response.setStatus(status);
            response.setMessage(generateMessage(status));

            long duration = System.currentTimeMillis() - startTime;
            logger.info("========================================");
            logger.info("KYC verification completed for customer: {} - Status: {} - Duration: {}ms",
                    request.getCustomerId(), status, duration);
            logger.info("========================================");

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            logger.error("Unexpected error during verification for customer: {} after {}ms", request.getCustomerId(), duration, e);
            response.addError("Unexpected error during verification: " + e.getMessage());
            response.setStatus(VerificationStatus.REJECTED);
            response.setMessage("Verification failed due to system error");
        }

        return response;
    }

    private void verifyDocument(KycRequest request, KycResponse response) {
        logger.debug("Step 1/4: Document verification");
        try {
            if (decisionEngine.isDocumentExpired(request.getExpiryDate())) {
                logger.warn("Document expired for customer: {} - Expiry date: {}", request.getCustomerId(), request.getExpiryDate());
                response.addError("Document expired on: " + request.getExpiryDate());
            }

            DocumentVerificationRequest docRequest = new DocumentVerificationRequest(
                    request.getCustomerId(),
                    request.getDocumentType(),
                    request.getDocumentNumber(),
                    request.getExpiryDate(),
                    request.getDocumentImageUrl()
            );
            DocumentVerificationResponse docResponse = documentClient.verify(docRequest);
            response.setDocumentVerification(docResponse);
        } catch (KycException e) {
            logger.warn("Document verification failed for customer: {} - Error: {}", request.getCustomerId(), e.getMessage());
            response.addError("Document verification failed: " + e.getMessage());
        }
    }

    private void verifyBiometric(KycRequest request, KycResponse response) {
        logger.debug("Step 2/4: Biometric verification");
        try {
            BiometricRequest bioRequest = new BiometricRequest(
                    request.getCustomerId(),
                    request.getSelfieUrl(),
                    request.getIdPhotoUrl()
            );
            BiometricResponse bioResponse = biometricClient.verify(bioRequest);
            response.setBiometricVerification(bioResponse);
        } catch (KycException e) {
            logger.warn("Biometric verification failed for customer: {} - Error: {}", request.getCustomerId(), e.getMessage());
            response.addError("Biometric verification failed: " + e.getMessage());
        }
    }

    private void verifyAddress(KycRequest request, KycResponse response) {
        logger.debug("Step 3/4: Address verification");
        try {
            if (!decisionEngine.isProofDateValid(request.getProofDate())) {
                logger.warn("Address proof is old for customer: {} - Proof date: {}", request.getCustomerId(), request.getProofDate());
                response.addError("Address proof is older than 90 days: " + request.getProofDate());
            }

            AddressVerificationRequest addressRequest = new AddressVerificationRequest(
                    request.getCustomerId(),
                    request.getAddress(),
                    request.getProofType(),
                    request.getProofDate(),
                    request.getProofUrl()
            );
            AddressVerificationResponse addressResponse = addressClient.verify(addressRequest);
            response.setAddressVerification(addressResponse);
        } catch (KycException e) {
            logger.warn("Address verification failed for customer: {} - Error: {}", request.getCustomerId(), e.getMessage());
            response.addError("Address verification failed: " + e.getMessage());
        }
    }

    private void verifySanctions(KycRequest request, KycResponse response) {
        logger.debug("Step 4/4: Sanctions check (CRITICAL)");
        try {
            SanctionsCheckRequest sanctionsRequest = new SanctionsCheckRequest(
                    request.getCustomerId(),
                    request.getFullName(),
                    request.getDateOfBirth(),
                    request.getNationality()
            );
            SanctionsCheckResponse sanctionsResponse = sanctionsClient.check(sanctionsRequest);
            response.setSanctionsCheck(sanctionsResponse);
        } catch (KycException e) {
            logger.error("CRITICAL: Sanctions check failed for customer: {} - Error: {}", request.getCustomerId(), e.getMessage());
            response.addError("Sanctions check failed (CRITICAL): " + e.getMessage());
        }
    }

    private String generateMessage(VerificationStatus status) {
        return switch (status) {
            case APPROVED -> "All verification checks passed successfully";
            case REJECTED -> "Verification rejected due to critical issues";
            case MANUAL_REVIEW -> "Verification requires manual review";
        };
    }
}
