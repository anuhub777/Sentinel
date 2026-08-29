package com.anubhav.ratelimiter.limiter;

import com.anubhav.ratelimiter.config.RateLimiterProperties;
import com.anubhav.ratelimiter.model.RateLimitResult;
import com.anubhav.ratelimiter.storage.RateLimitStorage;
import org.springframework.stereotype.Component;

@Component
public class TokenBucketRateLimiter implements RateLimiter {

    private final RateLimitStorage storage;
    private final int capacity;
    private final long windowSizeInMillis;

    public TokenBucketRateLimiter(
            RateLimitStorage storage,
            RateLimiterProperties properties
    ) {
        this.storage = storage;
        this.capacity = properties.getMaxRequests();
        this.windowSizeInMillis = properties.getWindowSize();
    }

    @Override
    public RateLimitResult allowRequest(String clientId) {
        return allowRequest(clientId, this.capacity);
    }

    @Override
    public RateLimitResult allowRequest(String clientId, int effectiveLimit) {

        long currentTime = System.currentTimeMillis();

        Double tokens = storage.getTokens(clientId);
        Long lastRefillTime = storage.getLastRefillTime(clientId);

        // First request: create a full bucket
        if (tokens == null || lastRefillTime == null) {

            storage.saveTokens(clientId, effectiveLimit - 1);
            storage.saveLastRefillTime(clientId, currentTime);

            return new RateLimitResult(
                    true,
                    effectiveLimit - 1,
                    0
            );
        }

        long elapsedTime = currentTime - lastRefillTime;

        double refillRate = (double) effectiveLimit / windowSizeInMillis;

        double tokensToAdd = elapsedTime * refillRate;

        tokens = Math.min(effectiveLimit, tokens + tokensToAdd);

        if (tokens < 1) {

            long retryAfter = (long) Math.ceil(
                    (1 - tokens) / refillRate / 1000
            );

            storage.saveTokens(clientId, tokens);
            storage.saveLastRefillTime(clientId, currentTime);

            return new RateLimitResult(
                    false,
                    0,
                    retryAfter
            );
        }

        tokens--;

        storage.saveTokens(clientId, tokens);
        storage.saveLastRefillTime(clientId, currentTime);

        return new RateLimitResult(
                true,
                (long) Math.floor(tokens),
                0
        );
    }
}