package com.anubhav.ratelimiter.limiter;
import com.anubhav.ratelimiter.model.RateLimitResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.anubhav.ratelimiter.config.RateLimiterProperties;
import com.anubhav.ratelimiter.storage.RateLimitStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class SlidingWindowRateLimiterTest {

    @Mock
    private RateLimitStorage storage;

    private SlidingWindowRateLimiter limiter;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        RateLimiterProperties properties = new RateLimiterProperties();
        properties.setMaxRequests(5);
        properties.setWindowSize(60000);

        limiter = new SlidingWindowRateLimiter(storage, properties);
    }

    @Test
    void shouldAllowFirstRequest() {

        when(storage.countRequests("anubhav")).thenReturn(0L);

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertTrue(result.isAllowed());
        assertEquals(4, result.getRemainingRequests());

        verify(storage).addRequest(
                eq("anubhav"),
                anyString(),
                anyLong()
        );
    }
    @Test
    void shouldRejectWhenLimitReached() {

        when(storage.countRequests("anubhav")).thenReturn(5L);
        when(storage.getOldestRequestTimestamp("anubhav"))
                .thenReturn(System.currentTimeMillis() - 1000);

        RateLimitResult result = limiter.allowRequest("anubhav");

        assertFalse(result.isAllowed());
        assertEquals(0, result.getRemainingRequests());

        verify(storage).getOldestRequestTimestamp("anubhav");
    }

    @Test
    void shouldRemoveExpiredRequestsBeforeCounting() {

        when(storage.countRequests("anubhav")).thenReturn(0L);

        RateLimitResult result = limiter.allowRequest("anubhav");

        verify(storage).removeExpiredRequests(
                eq("anubhav"),
                anyLong()
        );

        assertTrue(result.isAllowed());
    }
}