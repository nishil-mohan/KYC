# Logging, Retry Mechanism, and Rate Limiting Implementation

## Overview
This document describes the logging, retry mechanism, and rate limiting implementation for the eKYC Verification Service.

## Changes Summary

### 1. Logging Implementation (Log4j2)

#### Dependencies Added
- `log4j-api` 2.24.3
- `log4j-core` 2.24.3
- `log4j-slf4j2-impl` 2.24.3

#### Configuration File
**Location:** `src/main/resources/log4j2.xml`

**Appenders:**
- **Console Appender**: Logs to stdout with timestamp, thread, log level, logger name, and message
- **RollingFile Appender**: Logs to `logs/kyc-service.log` with daily rotation and 10MB size limit
- **ErrorFile Appender**: Logs ERROR level and above to `logs/kyc-service-error.log`

**Log Levels:**
- `com.mal.kyc`: INFO level (general application logs)
- `com.mal.kyc.client`: DEBUG level (detailed HTTP client logs)
- Root: INFO level

#### Logging Added To

1. **HttpClientWrapper**
   - Initialization logs
   - Request attempt logs (with retry attempts)
   - Response status codes
   - 5xx error warnings
   - Timeout warnings
   - Retry backoff logs
   - Final failure errors

2. **Service Clients**
   - DocumentVerificationClient
   - BiometricClient
   - AddressVerificationClient
   - SanctionsCheckClient (with CRITICAL markers)
   - Initialization logs with service URLs and timeouts
   - Request start logs
   - Response success logs with results
   - Failure error logs

3. **KycVerificationService**
   - Initialization logs
   - Verification start/end logs with visual separators
   - Step-by-step logs (1/4, 2/4, 3/4, 4/4)
   - Duration tracking
   - Document expiry warnings
   - Address proof age warnings
   - Critical sanctions warnings

4. **DecisionEngine**
   - Decision determination logs
   - APPROVED decisions (INFO level)
   - REJECTED decisions (ERROR level)
   - MANUAL_REVIEW decisions (WARN level)
   - Specific reason logs for each decision

### 2. Retry Mechanism with Exponential Backoff

#### Implementation Details

**Location:** `HttpClientWrapper.post()` method

**Parameters:**
- **Max Retries**: 3 attempts
- **Initial Backoff**: 1000ms (1 second)
- **Backoff Strategy**: Exponential (2^(attempt-1))
  - Attempt 1: 0ms (immediate)
  - Attempt 2: 1000ms (1s)
  - Attempt 3: 2000ms (2s)
  - Total backoff: 3 seconds

**Retry Triggers:**
1. **Timeout Exception** (`HttpTimeoutException`)
   - Occurs when service doesn't respond within timeout period
   - Retries up to 3 times

2. **5xx Server Errors** (Status codes 500-599)
   - Includes 500, 502, 503, 504, etc.
   - Retries up to 3 times

**Non-Retryable Scenarios:**
- 4xx Client Errors (400, 401, 403, 404, etc.) - Immediate failure
- 2xx Success - No retry needed
- Network errors - Immediate failure

#### Retry Flow

```
Attempt 1: Immediate call
    ↓
  Fail (5xx or timeout)?
    ↓
  Wait 1 second
    ↓
Attempt 2: Retry
    ↓
  Fail (5xx or timeout)?
    ↓
  Wait 2 seconds
    ↓
Attempt 3: Final retry
    ↓
  Still fail?
    ↓
  Throw KycException
```

### 3. Error Handling for 5xx Errors

#### Sanctions Service (CRITICAL)
- **5xx Error** → Retry 3 times → If all fail → `REJECTED`
- **Timeout** → Retry 3 times → If all fail → `REJECTED`
- Sanctions service failure is treated as critical and always results in rejection

#### Non-Critical Services (Document, Biometric, Address)
- **5xx Error** → Retry 3 times → If all fail → `MANUAL_REVIEW`
- **Timeout** → Retry 3 times → If all fail → `MANUAL_REVIEW`
- Non-critical service failures allow partial verification

#### Decision Logic

```java
if (sanctionsCheck == null || sanctionsCheck.status == "HIT") {
    return REJECTED;  // Critical failure
}

if (documentCheck == null || documentCheck.failed) {
    return MANUAL_REVIEW;  // Non-critical failure
}

if (biometricCheck == null || biometricCheck.failed) {
    return MANUAL_REVIEW;  // Non-critical failure
}

if (addressCheck == null || addressCheck.failed) {
    return MANUAL_REVIEW;  // Non-critical failure
}

return APPROVED;  // All checks passed
```

## Test Coverage

### New Test Cases Added

1. **testRetryMechanismRecovery**
   - Simulates service recovering on 3rd attempt
   - Verifies exponential backoff timing
   - Expects: APPROVED status

2. **testRetryMechanismMaxRetriesExceeded**
   - Simulates service failing all 3 attempts
   - Verifies exactly 3 attempts are made
   - Expects: MANUAL_REVIEW status for non-critical services

3. **testRetryMechanismTimeout**
   - Simulates service timeout with retries
   - Verifies timeout handling
   - Expects: MANUAL_REVIEW status

4. **testSanctionsRetryStillRejects**
   - Simulates sanctions service 5xx error with retries
   - Verifies sanctions failure leads to REJECTED
   - Expects: REJECTED status (not MANUAL_REVIEW)

### Total Test Suite
- **11 test cases** (previously 7, added 4 new retry tests)
- All tests validate retry behavior and error handling

## Usage Example

### Viewing Logs

**Console Output:**
```
2026-03-13 14:30:15.123 [main] INFO  KycVerificationService - ========================================
2026-03-13 14:30:15.125 [main] INFO  KycVerificationService - Starting KYC verification for customer: Jane Doe (CUST-001)
2026-03-13 14:30:15.126 [main] INFO  KycVerificationService - ========================================
2026-03-13 14:30:15.127 [main] DEBUG HttpClientWrapper - Attempt 1/3 for service: DocumentVerificationService
2026-03-13 14:30:15.450 [main] INFO  HttpClientWrapper - Service: DocumentVerificationService completed successfully on attempt 1
2026-03-13 14:30:15.500 [main] INFO  DecisionEngine - Decision: APPROVED - All checks passed for customer: CUST-001
```

**Log Files:**
- `logs/kyc-service.log` - All logs
- `logs/kyc-service-error.log` - Errors only

### Running Tests

```bash
# Run all tests
mvn test

# Run specific retry test
mvn test -Dtest=KycVerificationServiceTest#testRetryMechanismRecovery

# Run with verbose logging
mvn test -X
```

## Performance Considerations

### Timeout Scenarios

1. **All Services Success** (No retries)
   - Expected time: ~5-8 seconds (sequential calls)

2. **One Service Fails Once, Recovers** (1 retry)
   - Expected time: +1 second backoff

3. **One Service Fails Twice, Recovers** (2 retries)
   - Expected time: +3 seconds backoff (1s + 2s)

4. **One Service Fails All Attempts** (3 attempts)
   - Expected time: +3 seconds backoff (1s + 2s) + 3 service calls

### Maximum Possible Duration

```
Document Service: 5s timeout × 3 attempts = 15s + 3s backoff = 18s
Biometric Service: 8s timeout × 3 attempts = 24s + 3s backoff = 27s
Address Service: 5s timeout × 3 attempts = 15s + 3s backoff = 18s
Sanctions Service: 3s timeout × 3 attempts = 9s + 3s backoff = 12s
---------------------------------------------------------------
Total Maximum: ~75 seconds (if all services fail all retries)
```

In practice, services typically succeed on first attempt, so total time is usually 5-10 seconds.

## Configuration

### Adjusting Retry Parameters

**File:** `HttpClientWrapper.java`

```java
private static final int MAX_RETRIES = 3;           // Change max attempts
private static final long INITIAL_BACKOFF_MS = 1000; // Change initial backoff
```

### Adjusting Log Levels

**File:** `src/main/resources/log4j2.xml`

```xml
<!-- Set to DEBUG for detailed logs -->
<Logger name="com.mal.kyc" level="debug" additivity="false">
    <AppenderRef ref="Console"/>
</Logger>

<!-- Set to TRACE for very detailed logs (includes request bodies) -->
<Logger name="com.mal.kyc.client" level="trace" additivity="false">
    <AppenderRef ref="Console"/>
</Logger>
```

## Best Practices

1. **Monitor Retry Rates**
   - High retry rates indicate downstream service issues
   - Review logs for patterns of failures

2. **Log Analysis**
   - Use log aggregation tools (ELK, Splunk) for production
   - Set up alerts for ERROR level logs
   - Monitor CRITICAL markers for sanctions issues

3. **Performance Tuning**
   - Adjust timeouts based on service SLAs
   - Consider parallel execution for better performance (future enhancement)
   - Monitor total verification duration

4. **Error Handling**
   - Always check response errors list
   - Sanctions failures should trigger immediate action
   - MANUAL_REVIEW cases should be queued for human review

## Future Enhancements

1. **Circuit Breaker Pattern**
   - Prevent repeated calls to failing services
   - Fallback mechanisms

2. **Parallel Execution**
   - Call all 4 services in parallel instead of sequentially
   - Reduce total verification time from 21s to ~8s

3. **Metrics and Monitoring**
   - Integration with Prometheus/Grafana
   - Track success rates, retry rates, latencies

4. **Configurable Retry Policies**
   - Externalize retry configuration
   - Different policies per service

5. **Adaptive Backoff**
   - Adjust backoff based on service health
   - Jitter to prevent thundering herd

## Files Modified

1. `pom.xml` - Added log4j2 dependencies
2. `src/main/resources/log4j2.xml` - Log configuration (NEW)
3. `src/main/java/com/mal/kyc/client/HttpClientWrapper.java` - Retry + logging
4. `src/main/java/com/mal/kyc/client/DocumentVerificationClient.java` - Logging
5. `src/main/java/com/mal/kyc/client/BiometricClient.java` - Logging
6. `src/main/java/com/mal/kyc/client/AddressVerificationClient.java` - Logging
7. `src/main/java/com/mal/kyc/client/SanctionsCheckClient.java` - Logging
8. `src/main/java/com/mal/kyc/KycVerificationService.java` - Logging
9. `src/main/java/com/mal/kyc/decision/DecisionEngine.java` - Logging
10. `src/test/java/com/mal/kyc/KycVerificationServiceTest.java` - Added 4 retry tests

## Rate Limiting (Addition)

### Implementation

**Rate Limiter**: Sliding window algorithm with 10 requests per minute per service

**Key Features:**
- ✅ Per-service tracking (independent limits)
- ✅ Thread-safe implementation
- ✅ Automatic timestamp cleanup
- ✅ Request blocking (not queuing)
- ✅ Detailed logging

**Integration:**
- Rate limit checked BEFORE each HTTP request
- Applies to retry attempts as well
- Blocks requests exceeding limit immediately

**Error Handling:**
- `RateLimitExceededException` thrown when limit exceeded
- Treated as service failure → REJECTED/MANUAL_REVIEW
- Includes retry-after timing information

**Testing:**
- 7 unit tests in `RateLimiterTest.java`
- 3 integration tests in `KycVerificationServiceTest.java`

**Documentation:** See `RATE_LIMITING_DOCUMENTATION.md` for complete details

## Summary

✅ **Logging**: Comprehensive logging across all components with log4j2
✅ **Retry Mechanism**: 3 attempts with exponential backoff (1s, 2s)
✅ **5xx Error Handling**: Automatic retries for 5xx errors
✅ **Timeout Handling**: Automatic retries for timeouts
✅ **Rate Limiting**: 10 requests per minute per service with sliding window
✅ **Sanctions Critical**: Sanctions failures → REJECTED
✅ **Non-Critical Services**: Other service failures → MANUAL_REVIEW
✅ **Test Coverage**: 21 test cases total (11 original + 4 retry + 3 rate limit integration + 7 rate limiter unit)
✅ **Documentation**: Complete implementation documentation
