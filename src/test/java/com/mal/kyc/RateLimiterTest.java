package com.mal.kyc;

import com.mal.kyc.ratelimit.RateLimitExceededException;
import com.mal.kyc.ratelimit.RateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class RateLimiterTest {

    private RateLimiter rateLimiter;

    @BeforeEach
    public void setup() {
        rateLimiter = new RateLimiter(10);
    }

    @Test
    @DisplayName("Allows requests under the limit")
    public void testAllowsRequestsUnderLimit() {
        String serviceName = "TestService";

        assertDoesNotThrow(() -> {
            for (int i = 0; i < 10; i++) {
                rateLimiter.checkRateLimit(serviceName);
            }
        });

        assertEquals(10, rateLimiter.getCurrentRequestCount(serviceName));
    }

    @Test
    @DisplayName("Blocks requests exceeding the limit")
    public void testBlocksRequestsExceedingLimit() {
        String serviceName = "TestService";

        assertDoesNotThrow(() -> {
            for (int i = 0; i < 10; i++) {
                rateLimiter.checkRateLimit(serviceName);
            }
        });

        RateLimitExceededException exception = assertThrows(RateLimitExceededException.class, () -> {
            rateLimiter.checkRateLimit(serviceName);
        });

        assertEquals(serviceName, exception.getServiceName());
        assertEquals(10, exception.getMaxRequests());
        assertEquals(10, exception.getCurrentRequests());
        assertTrue(exception.getRetryAfterMs() > 0);

        System.out.println("Rate limit exception message: " + exception.getMessage());
        System.out.println("Retry after: " + exception.getRetryAfterMs() + "ms");
    }

    @Test
    @DisplayName("Rate limit resets after sliding window")
    public void testRateLimitResetAfterWindow() throws InterruptedException {
        String serviceName = "TestService";

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));
        }

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiter.checkRateLimit(serviceName);
        });

        Thread.sleep(1100);

        assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));

        assertEquals(10, rateLimiter.getCurrentRequestCount(serviceName));

        System.out.println("Test passed: Rate limit reset after sliding window");
    }

    @Test
    @DisplayName("Rate limits are tracked independently per service")
    public void testIndependentRateLimitsPerService() {
        String service1 = "Service1";
        String service2 = "Service2";

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(service1));
        }

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiter.checkRateLimit(service1);
        });

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(service2));
        }

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiter.checkRateLimit(service2);
        });

        assertEquals(10, rateLimiter.getCurrentRequestCount(service1));
        assertEquals(10, rateLimiter.getCurrentRequestCount(service2));

        System.out.println("Test passed: Independent rate limits maintained");
    }

    @Test
    @DisplayName("Manual reset clears rate limit for specific service")
    public void testManualResetForService() {
        String serviceName = "TestService";

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));
        }

        assertThrows(RateLimitExceededException.class, () -> {
            rateLimiter.checkRateLimit(serviceName);
        });

        rateLimiter.resetService(serviceName);

        assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));
        assertEquals(1, rateLimiter.getCurrentRequestCount(serviceName));

        System.out.println("Test passed: Manual reset works correctly");
    }

    @Test
    @DisplayName("ResetAll clears all service rate limits")
    public void testResetAll() {
        String service1 = "Service1";
        String service2 = "Service2";

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(service1));
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(service2));
        }

        assertEquals(5, rateLimiter.getCurrentRequestCount(service1));
        assertEquals(5, rateLimiter.getCurrentRequestCount(service2));

        rateLimiter.resetAll();

        assertEquals(0, rateLimiter.getCurrentRequestCount(service1));
        assertEquals(0, rateLimiter.getCurrentRequestCount(service2));

        System.out.println("Test passed: ResetAll clears all services");
    }

    @Test
    @DisplayName("Sliding window properly removes old timestamps")
    public void testSlidingWindowCleanup() throws InterruptedException {
        String serviceName = "TestService";

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));
        }

        assertEquals(5, rateLimiter.getCurrentRequestCount(serviceName));

        Thread.sleep(1100);

        assertEquals(0, rateLimiter.getCurrentRequestCount(serviceName));

        for (int i = 0; i < 10; i++) {
            assertDoesNotThrow(() -> rateLimiter.checkRateLimit(serviceName));
        }

        assertEquals(10, rateLimiter.getCurrentRequestCount(serviceName));

        System.out.println("Test passed: Sliding window cleanup works");
    }
}
