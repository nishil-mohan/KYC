package com.mal.kyc;

import com.mal.kyc.model.KycRequest;
import com.mal.kyc.model.KycResponse;

public class Main {
    public static void main(String[] args) {
        System.out.println("=== eKYC Verification Service Demo ===\n");

        ServiceConfig config = new ServiceConfig(
                "https://document-service.example.com",
                "https://biometric-service.example.com",
                "https://address-service.example.com",
                "https://sanctions-service.example.com"
        );

        KycVerificationService verificationService = new KycVerificationService(config);

        KycRequest request = createSampleRequest();

        System.out.println("Starting KYC verification for customer: " + request.getCustomerId());
        System.out.println("Customer: " + request.getFullName());
        System.out.println("Document: " + request.getDocumentType() + " - " + request.getDocumentNumber());
        System.out.println();

        KycResponse response = verificationService.verify(request);

        System.out.println("=== Verification Results ===");
        System.out.println("Customer ID: " + response.getCustomerId());
        System.out.println("Final Status: " + response.getStatus());
        System.out.println("Message: " + response.getMessage());
        System.out.println();

        if (response.getDocumentVerification() != null) {
            System.out.println("Document Verification:");
            System.out.println("  Status: " + response.getDocumentVerification().getStatus());
            System.out.println("  Confidence: " + response.getDocumentVerification().getConfidence() + "%");
        }

        if (response.getBiometricVerification() != null) {
            System.out.println("Biometric Verification:");
            System.out.println("  Status: " + response.getBiometricVerification().getStatus());
            System.out.println("  Confidence: " + response.getBiometricVerification().getConfidence() + "%");
            System.out.println("  Similarity Score: " + response.getBiometricVerification().getSimilarityScore());
        }

        if (response.getAddressVerification() != null) {
            System.out.println("Address Verification:");
            System.out.println("  Status: " + response.getAddressVerification().getStatus());
            System.out.println("  Confidence: " + response.getAddressVerification().getConfidence() + "%");
        }

        if (response.getSanctionsCheck() != null) {
            System.out.println("Sanctions Check:");
            System.out.println("  Status: " + response.getSanctionsCheck().getStatus());
            System.out.println("  Match Count: " + response.getSanctionsCheck().getMatchCount());
        }

        if (!response.getErrors().isEmpty()) {
            System.out.println("\nErrors/Warnings:");
            for (String error : response.getErrors()) {
                System.out.println("  - " + error);
            }
        }

        System.out.println("\n=== End of Verification ===");
    }

    private static KycRequest createSampleRequest() {
        KycRequest request = new KycRequest();
        request.setCustomerId("CUST-001");
        request.setFullName("Jane Doe");
        request.setDateOfBirth("1990-05-15");
        request.setNationality("US");

        request.setDocumentType("PASSPORT");
        request.setDocumentNumber("P12345678");
        request.setExpiryDate("2027-12-31");
        request.setDocumentImageUrl("https://example.com/documents/passport.jpg");

        request.setSelfieUrl("https://example.com/photos/selfie.jpg");
        request.setIdPhotoUrl("https://example.com/photos/id_photo.jpg");

        request.setAddress("123 Main St, Springfield, IL 62701");
        request.setProofType("UTILITY_BILL");
        request.setProofDate("2025-12-15");
        request.setProofUrl("https://example.com/proofs/utility_bill.pdf");

        return request;
    }
}