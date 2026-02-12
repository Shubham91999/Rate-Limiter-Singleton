package com.example.RateLimiterSingleton.service;

import com.example.RateLimiterSingleton.model.RateLimitDecision;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;


public class RateLimiterServiceTest {
    @Test
    void allowsRequestsUpToCapacityThenBlocks() {
        RateLimiterService service = new RateLimiterService();

        // Make refill zero to keep the test deterministic
        service.setDefaultLimits(3, 0.0);

        String key = "test-key";

        RateLimitDecision d1 = service.tryConsume(key);
        RateLimitDecision d2 = service.tryConsume(key);
        RateLimitDecision d3 = service.tryConsume(key);
        RateLimitDecision d4 = service.tryConsume(key);

        assertTrue(d1.isAllowed());
        assertTrue(d2.isAllowed());
        assertTrue(d3.isAllowed());
        assertFalse(d4.isAllowed()); // 4th should block
    }

    @Test
    void perKeyBucketsAreIndependent() {
        RateLimiterService service = new RateLimiterService();
        service.setDefaultLimits(1, 0.0);

        // keyA has capacity 1
        assertTrue(service.tryConsume("keyA").isAllowed());
        assertFalse(service.tryConsume("keyA").isAllowed());

        // keyB is independent, so it should also allow once
        assertTrue(service.tryConsume("keyB").isAllowed());
        assertFalse(service.tryConsume("keyB").isAllowed());
    }

    @Test
    void canUpdateLimitsForSpecificKey() {
        RateLimiterService service = new RateLimiterService();
        service.setDefaultLimits(10, 1.0);

        String key = "custom-key";

        // Override limits for this key
        service.setLimitsForKey(key, 2, 0.0);

        assertTrue(service.tryConsume(key).isAllowed());
        assertTrue(service.tryConsume(key).isAllowed());
        assertFalse(service.tryConsume(key).isAllowed());
    }

    @Test
    void refillAddsTokensOverTime() throws InterruptedException {
        RateLimiterService service = new RateLimiterService();

        // capacity=1, refill=1 token/sec
        service.setDefaultLimits(1, 1.0);

        String key = "refill-key";

        // consume 1 token
        assertTrue(service.tryConsume(key).isAllowed());

        // now should block
        assertFalse(service.tryConsume(key).isAllowed());

        // wait a bit over 1 sec for refill
        Thread.sleep(1100);

        // should allow again
        assertTrue(service.tryConsume(key).isAllowed());
    }
}
