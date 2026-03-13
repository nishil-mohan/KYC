package com.mal.kyc.decision;

import com.mal.kyc.model.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public class DecisionEngine {
    private static final Logger logger = LogManager.getLogger(DecisionEngine.class);

    public VerificationStatus determineStatus(KycResponse response) {
        logger.debug("Determining verification status for customer: {}", response.getCustomerId());

        if (hasSanctionsIssue(response)) {
            logger.error("Decision: REJECTED - Sanctions issue detected for customer: {}", response.getCustomerId());
            return VerificationStatus.REJECTED;
        }

        if (hasDocumentIssue(response)) {
            boolean expired = response.getDocumentVerification() != null && isDocumentExpired(response);
            if (expired) {
                logger.error("Decision: REJECTED - Document expired for customer: {}", response.getCustomerId());
                return VerificationStatus.REJECTED;
            } else {
                logger.warn("Decision: MANUAL_REVIEW - Document issue for customer: {}", response.getCustomerId());
                return VerificationStatus.MANUAL_REVIEW;
            }
        }

        if (hasBiometricIssue(response)) {
            logger.warn("Decision: MANUAL_REVIEW - Biometric issue for customer: {}", response.getCustomerId());
            return VerificationStatus.MANUAL_REVIEW;
        }

        if (hasAddressIssue(response)) {
            logger.warn("Decision: MANUAL_REVIEW - Address issue for customer: {}", response.getCustomerId());
            return VerificationStatus.MANUAL_REVIEW;
        }

        logger.info("Decision: APPROVED - All checks passed for customer: {}", response.getCustomerId());
        return VerificationStatus.APPROVED;
    }

    private boolean hasSanctionsIssue(KycResponse response) {
        SanctionsCheckResponse sanctions = response.getSanctionsCheck();

        if (sanctions == null) {
            return true;
        }

        if ("HIT".equalsIgnoreCase(sanctions.getStatus())) {
            response.addError("Sanctions check returned a match");
            return true;
        }

        return false;
    }

    private boolean hasDocumentIssue(KycResponse response) {
        DocumentVerificationResponse doc = response.getDocumentVerification();

        if (doc == null) {
            response.addError("Document verification service failed");
            return true;
        }

        if (!"PASS".equalsIgnoreCase(doc.getStatus())) {
            response.addError("Document verification status: " + doc.getStatus());
            return true;
        }

        if (doc.getConfidence() == null || doc.getConfidence() <= 85) {
            response.addError("Document verification confidence too low: " + doc.getConfidence());
            return true;
        }

        return false;
    }

    private boolean isDocumentExpired(KycResponse response) {
        return response.getErrors().stream()
                .anyMatch(error -> error.toLowerCase().contains("expired"));
    }

    private boolean hasBiometricIssue(KycResponse response) {
        BiometricResponse biometric = response.getBiometricVerification();

        if (biometric == null) {
            response.addError("Biometric verification service failed");
            return true;
        }

        if (!"PASS".equalsIgnoreCase(biometric.getStatus())) {
            response.addError("Biometric verification status: " + biometric.getStatus());
            return true;
        }

        if (biometric.getConfidence() == null || biometric.getConfidence() <= 85) {
            response.addError("Biometric confidence too low: " + biometric.getConfidence());
            return true;
        }

        if (biometric.getSimilarityScore() == null || biometric.getSimilarityScore() <= 85.0) {
            response.addError("Biometric similarity score too low: " + biometric.getSimilarityScore());
            return true;
        }

        return false;
    }

    private boolean hasAddressIssue(KycResponse response) {
        AddressVerificationResponse address = response.getAddressVerification();

        if (address == null) {
            response.addError("Address verification service failed");
            return true;
        }

        if (!"PASS".equalsIgnoreCase(address.getStatus())) {
            response.addError("Address verification status: " + address.getStatus());
            return true;
        }

        if (address.getConfidence() == null || address.getConfidence() <= 80) {
            response.addError("Address verification confidence too low: " + address.getConfidence());
            return true;
        }

        return false;
    }

    public boolean isProofDateValid(String proofDate) {
        try {
            LocalDate proof = LocalDate.parse(proofDate, DateTimeFormatter.ISO_LOCAL_DATE);
            LocalDate today = LocalDate.now();
            long daysBetween = ChronoUnit.DAYS.between(proof, today);
            return daysBetween <= 90;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isDocumentExpired(String expiryDate) {
        try {
            LocalDate expiry = LocalDate.parse(expiryDate, DateTimeFormatter.ISO_LOCAL_DATE);
            LocalDate today = LocalDate.now();
            return today.isAfter(expiry);
        } catch (Exception e) {
            return false;
        }
    }
}
