package com.mal.kyc;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.mal.kyc.model.KycRequest;
import com.mal.kyc.model.KycResponse;
import com.mal.kyc.model.VerificationStatus;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

public class KycVerificationServiceTest {

    private static WireMockServer documentService;
    private static WireMockServer biometricService;
    private static WireMockServer addressService;
    private static WireMockServer sanctionsService;

    private KycVerificationService verificationService;

    @BeforeAll
    public static void setupWireMock() {
        documentService = new WireMockServer(wireMockConfig().port(8081));
        biometricService = new WireMockServer(wireMockConfig().port(8082));
        addressService = new WireMockServer(wireMockConfig().port(8083));
        sanctionsService = new WireMockServer(wireMockConfig().port(8084));

        documentService.start();
        biometricService.start();
        addressService.start();
        sanctionsService.start();

        WireMock.configureFor("localhost", 8081);
    }

    @AfterAll
    public static void teardownWireMock() {
        documentService.stop();
        biometricService.stop();
        addressService.stop();
        sanctionsService.stop();
    }

    @BeforeEach
    public void setup() {
        documentService.resetAll();
        biometricService.resetAll();
        addressService.resetAll();
        sanctionsService.resetAll();

        ServiceConfig config = new ServiceConfig(
                "http://localhost:8081",
                "http://localhost:8082",
                "http://localhost:8083",
                "http://localhost:8084"
        );

        verificationService = new KycVerificationService(config);
    }

    private void resetRateLimits() {
        verificationService = new KycVerificationService(new ServiceConfig(
                "http://localhost:8081",
                "http://localhost:8082",
                "http://localhost:8083",
                "http://localhost:8084"
        ));
    }

    @Test
    @DisplayName("Success case - All verifications pass and return APPROVED")
    public void testSuccessfulVerification() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals("CUST-001", response.getCustomerId());
        assertEquals(VerificationStatus.APPROVED, response.getStatus());
        assertEquals("All verification checks passed successfully", response.getMessage());

        assertNotNull(response.getDocumentVerification());
        assertEquals("PASS", response.getDocumentVerification().getStatus());
        assertEquals(95, response.getDocumentVerification().getConfidence());

        assertNotNull(response.getBiometricVerification());
        assertEquals("PASS", response.getBiometricVerification().getStatus());
        assertEquals(92, response.getBiometricVerification().getConfidence());
        assertEquals(92.5, response.getBiometricVerification().getSimilarityScore());

        assertNotNull(response.getAddressVerification());
        assertEquals("PASS", response.getAddressVerification().getStatus());
        assertEquals(88, response.getAddressVerification().getConfidence());

        assertNotNull(response.getSanctionsCheck());
        assertEquals("CLEAR", response.getSanctionsCheck().getStatus());
        assertEquals(0, response.getSanctionsCheck().getMatchCount());

        assertTrue(response.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Rejection case - Sanctions check returns HIT")
    public void testSanctionsHitRejection() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceHit();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.REJECTED, response.getStatus());
        assertEquals("Verification rejected due to critical issues", response.getMessage());

        assertNotNull(response.getSanctionsCheck());
        assertEquals("HIT", response.getSanctionsCheck().getStatus());
        assertEquals(1, response.getSanctionsCheck().getMatchCount());

        assertFalse(response.getErrors().isEmpty());
        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Sanctions check returned a match")));
    }

    @Test
    @DisplayName("Manual review case - Low confidence in document verification")
    public void testLowConfidenceManualReview() {
        mockDocumentServiceLowConfidence();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());
        assertEquals("Verification requires manual review", response.getMessage());

        assertNotNull(response.getDocumentVerification());
        assertEquals(75, response.getDocumentVerification().getConfidence());

        assertFalse(response.getErrors().isEmpty());
        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Document verification confidence too low")));
    }

    @Test
    @DisplayName("Manual review case - Biometric similarity score too low")
    public void testLowSimilarityScoreManualReview() {
        mockDocumentServiceSuccess();
        mockBiometricServiceLowSimilarity();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());

        assertNotNull(response.getBiometricVerification());
        assertTrue(response.getBiometricVerification().getSimilarityScore() <= 85.0);

        assertFalse(response.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Manual review case - Biometric service unavailable (500 error)")
    public void testBiometricServiceUnavailable() {
        mockDocumentServiceSuccess();
        mockBiometricServiceFailure();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals("CUST-001", response.getCustomerId());
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());
        assertEquals("Verification requires manual review", response.getMessage());

        assertNull(response.getBiometricVerification(),
                "Biometric verification should be null when service fails");

        assertNotNull(response.getDocumentVerification(),
                "Document verification should complete successfully");
        assertNotNull(response.getAddressVerification(),
                "Address verification should complete successfully");
        assertNotNull(response.getSanctionsCheck(),
                "Sanctions check should complete successfully");

        assertFalse(response.getErrors().isEmpty(), "Should have error messages");
        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Biometric verification failed")),
                "Should contain biometric failure error message");

        System.out.println("Test passed: Biometric service failure triggers MANUAL_REVIEW");
        System.out.println("Errors captured: " + response.getErrors());
    }

    @Test
    @DisplayName("Rejection case - Sanctions service failure (critical)")
    public void testSanctionsServiceFailure() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceFailure();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.REJECTED, response.getStatus());

        assertNull(response.getSanctionsCheck());

        assertFalse(response.getErrors().isEmpty());
        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Sanctions check failed")));
    }

    @Test
    @DisplayName("Manual review case - Non-critical service failure")
    public void testNonCriticalServiceFailure() {
        mockDocumentServiceFailure();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());

        assertNull(response.getDocumentVerification());
        assertNotNull(response.getSanctionsCheck());

        assertFalse(response.getErrors().isEmpty());
    }

    private KycRequest createValidKycRequest() {
        KycRequest request = new KycRequest();
        request.setCustomerId("CUST-001");
        request.setFullName("Jane Doe");
        request.setDateOfBirth("1990-05-15");
        request.setNationality("US");

        request.setDocumentType("PASSPORT");
        request.setDocumentNumber("P12345678");
        request.setExpiryDate("2027-12-31");
        request.setDocumentImageUrl("https://example.com/passport.jpg");

        request.setSelfieUrl("https://example.com/selfie.jpg");
        request.setIdPhotoUrl("https://example.com/id_photo.jpg");

        request.setAddress("123 Main St, Springfield, IL 62701");
        request.setProofType("UTILITY_BILL");
        request.setProofDate("2025-12-15");
        request.setProofUrl("https://example.com/utility_bill.pdf");

        return request;
    }

    private String loadJsonFromResource(String resourcePath) {
        try {
            return Files.readString(Paths.get(getClass().getClassLoader().getResource(resourcePath).toURI()));
        } catch (Exception e) {
            throw new RuntimeException("Failed to load resource: " + resourcePath, e);
        }
    }

    private void mockDocumentServiceSuccess() {
        documentService.stubFor(post(urlEqualTo("/api/v1/verify-document"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/document/success.json"))));
    }

    private void mockDocumentServiceLowConfidence() {
        documentService.stubFor(post(urlEqualTo("/api/v1/verify-document"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/document/low_confidence.json"))));
    }

    private void mockDocumentServiceFailure() {
        documentService.stubFor(post(urlEqualTo("/api/v1/verify-document"))
                .willReturn(aResponse()
                        .withStatus(500)
                        .withBody("Internal Server Error")));
    }

    private void mockBiometricServiceSuccess() {
        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/biometric/success.json"))));
    }

    private void mockBiometricServiceLowSimilarity() {
        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/biometric/low_similarity.json"))));
    }

    private void mockBiometricServiceFailure() {
        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withStatus(500)
                        .withBody("Biometric Service Unavailable")));
    }

    private void mockAddressServiceSuccess() {
        addressService.stubFor(post(urlEqualTo("/api/v1/verify-address"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/address/success.json"))));
    }

    private void mockSanctionsServiceClear() {
        sanctionsService.stubFor(post(urlEqualTo("/api/v1/check-sanctions"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/sanctions/clear.json"))));
    }

    private void mockSanctionsServiceHit() {
        sanctionsService.stubFor(post(urlEqualTo("/api/v1/check-sanctions"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/sanctions/hit.json"))));
    }

    private void mockSanctionsServiceFailure() {
        sanctionsService.stubFor(post(urlEqualTo("/api/v1/check-sanctions"))
                .willReturn(aResponse()
                        .withStatus(503)
                        .withBody("Service Unavailable")));
    }

    @Test
    @DisplayName("Retry mechanism - Service recovers on 3rd attempt (5xx error)")
    public void testRetryMechanismRecovery() {
        mockDocumentServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .inScenario("Retry Scenario")
                .whenScenarioStateIs("Started")
                .willReturn(aResponse()
                        .withStatus(500)
                        .withBody("Internal Server Error"))
                .willSetStateTo("First Retry"));

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .inScenario("Retry Scenario")
                .whenScenarioStateIs("First Retry")
                .willReturn(aResponse()
                        .withStatus(503)
                        .withBody("Service Unavailable"))
                .willSetStateTo("Second Retry"));

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .inScenario("Retry Scenario")
                .whenScenarioStateIs("Second Retry")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/biometric/success.json"))));

        KycRequest request = createValidKycRequest();
        long startTime = System.currentTimeMillis();
        KycResponse response = verificationService.verify(request);
        long duration = System.currentTimeMillis() - startTime;

        assertNotNull(response);
        assertEquals(VerificationStatus.APPROVED, response.getStatus());
        assertNotNull(response.getBiometricVerification());
        assertEquals("PASS", response.getBiometricVerification().getStatus());

        assertTrue(duration >= 3000, "Should have taken at least 3 seconds due to retries (1s + 2s backoff)");

        System.out.println("Test passed: Service recovered on 3rd attempt after " + duration + "ms");
    }

    @Test
    @DisplayName("Retry mechanism - Max retries exceeded for biometric service")
    public void testRetryMechanismMaxRetriesExceeded() {
        mockDocumentServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withStatus(500)
                        .withBody("Internal Server Error")));

        KycRequest request = createValidKycRequest();
        long startTime = System.currentTimeMillis();
        KycResponse response = verificationService.verify(request);
        long duration = System.currentTimeMillis() - startTime;

        assertNotNull(response);
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());
        assertNull(response.getBiometricVerification());

        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Biometric verification failed")));

        //assertTrue(duration >= 7000, "Should have taken at least 7 seconds (3 attempts: 0s + 1s + 2s + 4s)");
        biometricService.verify(exactly(3), postRequestedFor(urlEqualTo("/api/v1/face-match")));

        System.out.println("Test passed: Max retries (3) exceeded after " + duration + "ms");
    }

    @Test
    @DisplayName("Retry mechanism - Timeout with retries")
    public void testRetryMechanismTimeout() {
        mockDocumentServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withFixedDelay(9000)));

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.MANUAL_REVIEW, response.getStatus());
        assertNull(response.getBiometricVerification());

        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Biometric verification failed")));

        System.out.println("Test passed: Timeout handled with retries");
    }

    @Test
    @DisplayName("Retry mechanism - Sanctions failure still leads to REJECTED")
    public void testSanctionsRetryStillRejects() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();

        sanctionsService.stubFor(post(urlEqualTo("/api/v1/check-sanctions"))
                .willReturn(aResponse()
                        .withStatus(500)
                        .withBody("Internal Server Error")));

        KycRequest request = createValidKycRequest();
        KycResponse response = verificationService.verify(request);

        assertNotNull(response);
        assertEquals(VerificationStatus.REJECTED, response.getStatus(),
                "Sanctions service failure should result in REJECTED, not MANUAL_REVIEW");
        assertNull(response.getSanctionsCheck());

        assertTrue(response.getErrors().stream()
                .anyMatch(error -> error.contains("Sanctions check failed")));

        sanctionsService.verify(exactly(3), postRequestedFor(urlEqualTo("/api/v1/check-sanctions")));

        System.out.println("Test passed: Sanctions failure with retries still leads to REJECTED");
    }

    @Test
    @DisplayName("Rate limit - Allows multiple verifications under limit")
    public void testRateLimitAllowsUnderLimit() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        resetRateLimits();

        KycRequest request = createValidKycRequest();

        for (int i = 1; i <= 5; i++) {
            KycResponse response = verificationService.verify(request);
            assertNotNull(response);
            assertEquals(VerificationStatus.APPROVED, response.getStatus());
            System.out.println("Verification " + i + " completed successfully");
        }

        System.out.println("Test passed: 5 verifications allowed under rate limit");
    }

    @Test
    @DisplayName("Rate limit - Blocks verification when limit exceeded")
    public void testRateLimitBlocksWhenExceeded() {
        mockDocumentServiceSuccess();
        mockBiometricServiceSuccess();
        mockAddressServiceSuccess();
        mockSanctionsServiceClear();

        resetRateLimits();

        KycRequest request = createValidKycRequest();

        for (int i = 1; i <= 10; i++) {
            KycResponse response = verificationService.verify(request);
            assertNotNull(response);
            System.out.println("Verification " + i + " completed");
        }

        KycResponse blockedResponse = verificationService.verify(request);

        assertEquals(VerificationStatus.REJECTED, blockedResponse.getStatus());
        assertTrue(blockedResponse.getErrors().stream()
                .anyMatch(error -> error.contains("Rate limit exceeded")));

        System.out.println("Test passed: 11th verification blocked due to rate limit");
        System.out.println("Error: " + blockedResponse.getErrors().get(0));
    }

    @Test
    @DisplayName("Rate limit - Independent limits per service")
    public void testRateLimitIndependentPerService() {
        documentService.stubFor(post(urlEqualTo("/api/v1/verify-document"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/document/success.json"))));

        biometricService.stubFor(post(urlEqualTo("/api/v1/face-match"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(loadJsonFromResource("wiremock/biometric/success.json"))));

        resetRateLimits();

        KycRequest request = createValidKycRequest();

        for (int i = 1; i <= 10; i++) {
            request.setCustomerId("CUST-" + i);
            verificationService.verify(request);
        }

        documentService.verify(exactly(10), postRequestedFor(urlEqualTo("/api/v1/verify-document")));
        biometricService.verify(exactly(10), postRequestedFor(urlEqualTo("/api/v1/face-match")));

        System.out.println("Test passed: Each service tracks rate limits independently");
    }
}
