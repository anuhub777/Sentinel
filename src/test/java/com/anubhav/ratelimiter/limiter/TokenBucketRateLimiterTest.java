package com.anubhav.ratelimiter.limiter;

import com.anubhav.ratelimiter.config.RateLimiterProperties;
import com.anubhav.ratelimiter.model.RateLimitResult;
import com.anubhav.ratelimiter.storage.RateLimitStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TokenBucketRateLimiterTest {

    @Mock
    private RateLimitStorage storage;

    private TokenBucketRateLimiter limiter;

    @BeforeEach
    void setUp() {

        MockitoAnnotations.openMocks(this);

        RateLimiterProperties properties = new RateLimiterProperties();
        properties.setMaxRequests(5);
        properties.setWindowSize(60000);

        limiter = new TokenBucketRateLimiter(storage, properties);
    }

    @Test
    void shouldAllowFirstRequest() {

        when(storage.getTokens("anubhav")).thenReturn(null);
        when(storage.getLastRefillTime("anubhav")).thenReturn(null);

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertTrue(result.isAllowed());
        assertEquals(4, result.getRemainingRequests());

        verify(storage).saveTokens("anubhav", 4.0);
    }

    @Test
    void shouldAllowRequestWithAvailableToken() {

        when(storage.getTokens("anubhav")).thenReturn(3.0);
        when(storage.getLastRefillTime("anubhav"))
                .thenReturn(System.currentTimeMillis());

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertTrue(result.isAllowed());
        assertEquals(2, result.getRemainingRequests());
    }

    @Test
    void shouldRejectWhenNoTokenAvailable() {

        when(storage.getTokens("anubhav")).thenReturn(0.0);
        when(storage.getLastRefillTime("anubhav"))
                .thenReturn(System.currentTimeMillis());

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertFalse(result.isAllowed());
        assertEquals(0, result.getRemainingRequests());
    }

    @Test
    void shouldRefillTokensOverTime() {

        long twentySecondsAgo = System.currentTimeMillis() - 20000;

        when(storage.getTokens("anubhav")).thenReturn(0.0);
        when(storage.getLastRefillTime("anubhav")).thenReturn(twentySecondsAgo);

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertTrue(result.isAllowed());
    }
}