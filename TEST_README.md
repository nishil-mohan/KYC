# eKYC Verification Service - Testing Guide

## Test Implementation Summary

A comprehensive test suite has been created using **JUnit 5** and **WireMock** to test the KYC verification service with mocked external dependencies. All WireMock stub responses are externalized to JSON files in the `src/test/resources/wiremock/` directory for better maintainability.

## Test Coverage

### Integration Tests (`KycVerificationServiceTest.java`) - 14 test cases:

#### Core Verification Tests (7 tests)

### 1. **Success Case** - `testSuccessfulVerification()`
- All 4 services return successful responses
- Document confidence: 95% (> 85% threshold)
- Biometric confidence: 92% (> 85% threshold)
- Biometric similarity: 92.5% (> 85% threshold)
- Address confidence: 88% (> 80% threshold)
- Sanctions: CLEAR
- **Expected Result**: `VerificationStatus.APPROVED`

### 2. **Rejection Case** - `testSanctionsHitRejection()`
- Sanctions check returns a HIT
- All other services pass
- **Expected Result**: `VerificationStatus.REJECTED`
- Validates that sanctions hit immediately rejects the application

### 3. **Manual Review Case** - `testLowConfidenceManualReview()`
- Document verification confidence: 75% (< 85% threshold)
- All other services pass
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates low confidence triggers manual review

### 4. **Manual Review Case** - `testLowSimilarityScoreManualReview()`
- Biometric similarity score: 80% (< 85% threshold)
- All other services pass
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates biometric similarity threshold enforcement

### 5. **Manual Review Case** - `testBiometricServiceUnavailable()` **[NEW]**
- Biometric service returns 500 error (service unavailable)
- All other services pass successfully
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates that non-critical biometric service failure triggers manual review
- Ensures other services continue processing (partial verification)
- Verifies error is captured in response

### 6. **Critical Failure** - `testSanctionsServiceFailure()`
- Sanctions service returns 503 (Service Unavailable)
- All other services pass
- **Expected Result**: `VerificationStatus.REJECTED`
- Validates that sanctions service failure is treated as critical

### 7. **Non-Critical Failure** - `testNonCriticalServiceFailure()`
- Document service returns 500 error
- All other services pass (including sanctions)
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates partial verification support

### 8. **Retry Mechanism - Recovery** - `testRetryMechanismRecovery()` **[NEW]**
- Biometric service fails twice (500, 503), succeeds on 3rd attempt
- Uses WireMock scenarios to simulate recovery
- **Expected Result**: `VerificationStatus.APPROVED`
- Validates retry mechanism with exponential backoff
- Verifies timing (at least 3 seconds due to 1s + 2s backoff)

### 9. **Retry Mechanism - Max Retries** - `testRetryMechanismMaxRetriesExceeded()` **[NEW]**
- Biometric service returns 500 error on all attempts
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates max 3 attempts are made
- Verifies timing (at least 7 seconds for retries with backoff)
- Confirms exactly 3 HTTP requests were made

### 10. **Retry Mechanism - Timeout** - `testRetryMechanismTimeout()` **[NEW]**
- Biometric service delays response beyond timeout (9s delay, 8s timeout)
- **Expected Result**: `VerificationStatus.MANUAL_REVIEW`
- Validates timeout handling with retries
- Ensures timeouts trigger retry logic

### 11. **Retry Mechanism - Sanctions Still Rejects** - `testSanctionsRetryStillRejects()` **[NEW]**
- Sanctions service returns 500 error on all attempts
- All other services pass
- **Expected Result**: `VerificationStatus.REJECTED` (not MANUAL_REVIEW)
- Validates sanctions service failures are critical
- Confirms exactly 3 retry attempts
- Ensures sanctions failures lead to rejection, not manual review

#### Rate Limiting Tests (3 tests)

### 12. **Rate Limit - Allows Under Limit** - `testRateLimitAllowsUnderLimit()` **[NEW]**
- Performs 5 complete KYC verifications
- All verifications should succeed
- **Expected Result**: All return `VerificationStatus.APPROVED`
- Validates rate limiting doesn't block legitimate requests

### 13. **Rate Limit - Blocks When Exceeded** - `testRateLimitBlocksWhenExceeded()` **[NEW]**
- Performs 10 successful verifications (at limit)
- 11th verification should be blocked
- **Expected Result**: 11th returns `VerificationStatus.REJECTED`
- Error message contains "Rate limit exceeded"
- Validates blocking behavior when limit is exceeded

### 14. **Rate Limit - Independent Per Service** - `testRateLimitIndependentPerService()` **[NEW]**
- Performs 10 verifications
- Verifies each service is called independently
- **Expected Result**: All services called 10 times
- Validates each service has independent rate limit tracking

### Unit Tests (`RateLimiterTest.java`) - 7 test cases:

1. **testAllowsRequestsUnderLimit** - Verifies 10 requests are allowed
2. **testBlocksRequestsExceedingLimit** - Verifies 11th request is blocked
3. **testRateLimitResetAfterWindow** - Tests sliding window expiration
4. **testIndependentRateLimitsPerService** - Validates per-service tracking
5. **testManualResetForService** - Tests reset functionality
6. **testResetAll** - Tests global reset
7. **testSlidingWindowCleanup** - Tests automatic timestamp cleanup

## WireMock Setup

The tests use 4 separate WireMock servers running on different ports:

- **Document Service**: `http://localhost:8081`
- **Biometric Service**: `http://localhost:8082`
- **Address Service**: `http://localhost:8083`
- **Sanctions Service**: `http://localhost:8084`

### WireMock Response Files

All mock responses are externalized to JSON files for better maintainability:

```
src/test/resources/wiremock/
├── document/
│   ├── success.json           # 95% confidence, PASS
│   └── low_confidence.json    # 75% confidence, PASS
├── biometric/
│   ├── success.json           # 92% confidence, 92.5% similarity
│   └── low_similarity.json    # 90% confidence, 80% similarity
├── address/
│   └── success.json           # 88% confidence, PASS
└── sanctions/
    ├── clear.json             # No sanctions match
    └── hit.json               # Sanctions match found
```

**Benefits of externalized responses:**
- Easy to modify test data without changing code
- Reusable across multiple tests
- Clear separation of test logic and test data
- Easier to add new test scenarios

Each test:
1. Loads appropriate JSON responses from resources
2. Sets up WireMock stubs for each service
3. Executes the verification
4. Validates the response status and data
5. Checks error messages

## Running the Tests

### Option 1: Using Maven (Command Line)

First, install Maven if not already installed:
```bash
brew install maven
```

Then run the tests:
```bash
# Run all tests
mvn test

# Run with verbose output
mvn test -X

# Run specific test class
mvn test -Dtest=KycVerificationServiceTest

# Run specific test method
mvn test -Dtest=KycVerificationServiceTest#testSuccessfulVerification
```

### Option 2: Using IntelliJ IDEA

1. Open the project in IntelliJ IDEA
2. Right-click on `src/test/java/com/mal/kyc/KycVerificationServiceTest.java`
3. Select "Run 'KycVerificationServiceTest'"
4. View results in the test runner panel

### Option 3: Using Gradle (if you prefer Gradle over Maven)

If you want to use Gradle instead, you would need to:
1. Create a `build.gradle` file
2. Add the same dependencies
3. Run: `./gradlew test`

## Test Output Example

When all tests pass, you should see:
```
[INFO] Running com.mal.kyc.KycVerificationServiceTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0

[INFO] Running com.mal.kyc.RateLimiterTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0

[INFO] Total: 21 tests, 0 failures, 0 errors, 0 skipped
```

## Dependencies Added

The following dependencies were added to `pom.xml` for testing:

```xml
<!-- JUnit 5 for testing -->
<dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>5.11.0</version>
    <scope>test</scope>
</dependency>

<!-- WireMock for mocking HTTP services -->
<dependency>
    <groupId>org.wiremock</groupId>
    <artifactId>wiremock</artifactId>
    <version>3.9.2</version>
    <scope>test</scope>
</dependency>
```

## Test Structure

```
src/test/java/com/mal/kyc/
└── KycVerificationServiceTest.java
    ├── @BeforeAll setupWireMock()             // Start all 4 WireMock servers
    ├── @AfterAll teardownWireMock()           // Stop all servers
    ├── @BeforeEach setup()                    // Reset stubs and create service instance
    ├── Test methods (7 total)
    ├── Helper: createValidKycRequest()        // Create valid test request
    ├── Helper: loadJsonFromResource()         // Load JSON from resource files
    └── Mock helpers for each service scenario
        ├── mockDocumentServiceSuccess()
        ├── mockDocumentServiceLowConfidence()
        ├── mockDocumentServiceFailure()
        ├── mockBiometricServiceSuccess()
        ├── mockBiometricServiceLowSimilarity()
        ├── mockBiometricServiceFailure() [NEW]
        ├── mockAddressServiceSuccess()
        ├── mockSanctionsServiceClear()
        ├── mockSanctionsServiceHit()
        └── mockSanctionsServiceFailure()
```

## Business Rules Validated

The tests validate all business rules:

1. ✅ Document confidence must be > 85%
2. ✅ Biometric confidence must be > 85%
3. ✅ Biometric similarity must be > 85%
4. ✅ Address confidence must be > 80%
5. ✅ Sanctions CLEAR is required for approval
6. ✅ Sanctions HIT → immediate rejection
7. ✅ Sanctions service failure → rejection (critical)
8. ✅ Non-critical service failures → manual review
9. ✅ Low confidence scores → manual review
10. ✅ All checks pass → approved

## Next Steps

To add more test coverage:

1. **Document expiry tests** - Test expired document rejection
2. **Address proof age tests** - Test proof older than 90 days
3. **Timeout tests** - Test service timeout handling
4. **Multiple failures** - Test combination of failures
5. **Edge cases** - Null values, empty strings, malformed JSON
6. **DecisionEngine unit tests** - Test decision logic in isolation
7. **Client unit tests** - Test individual service clients

## Troubleshooting

### Tests fail with "Connection refused"
- Ensure WireMock servers are starting on available ports
- Check no other services are using ports 8081-8084

### Tests timeout
- WireMock should respond immediately
- Check network/firewall settings if running in restricted environment

### Jackson deserialization errors
- Verify JSON response format matches DTO structure
- Check field naming (snake_case vs camelCase)
