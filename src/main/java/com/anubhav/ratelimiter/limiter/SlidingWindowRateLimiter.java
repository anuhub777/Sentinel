package com.anubhav.ratelimiter.limiter;

import com.anubhav.ratelimiter.config.RateLimiterProperties;
import com.anubhav.ratelimiter.model.RateLimitResult;
import com.anubhav.ratelimiter.storage.RateLimitStorage;
import org.springframework.stereotype.Component;

@Component
public class SlidingWindowRateLimiter implements RateLimiter {

    private final RateLimitStorage storage;
    private final int maxRequests;
    private final long windowSizeInMillis;

    public SlidingWindowRateLimiter(
            RateLimitStorage storage,
            RateLimiterProperties properties
    ) {
        this.storage = storage;
        this.maxRequests = properties.getMaxRequests();
        this.windowSizeInMillis = properties.getWindowSize();
    }

    @Override
    public RateLimitResult allowRequest(String clientId) {
        return allowRequest(clientId, this.maxRequests);
    }

    @Override
    public RateLimitResult allowRequest(String clientId, int effectiveLimit) {

        long currentTime = System.currentTimeMillis();
        long windowStart = currentTime - windowSizeInMillis;

        storage.removeExpiredRequests(clientId, windowStart);
        Long requestCount = storage.countRequests(clientId);

        if (requestCount >= effectiveLimit) {

            Long oldestRequest = storage.getOldestRequestTimestamp(clientId);

            long retryAfter = 0;

            if (oldestRequest != null) {
                retryAfter = Math.max(
                        0,
                        (oldestRequest + windowSizeInMillis - currentTime) / 1000
                );
            }

            return new RateLimitResult(
                    false,
                    0,
                    retryAfter
            );
        }

        String requestId = clientId + ":" + currentTime + ":" + System.nanoTime();

        storage.addRequest(
                clientId,
                requestId,
                currentTime
        );

        long remainingRequests = effectiveLimit - requestCount - 1;

        return new RateLimitResult(
                true,
                remainingRequests,
                0
        );
    }
}