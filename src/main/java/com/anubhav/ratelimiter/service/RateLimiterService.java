package com.anubhav.ratelimiter.service;

import com.anubhav.ratelimiter.config.RateLimiterProperties;
import com.anubhav.ratelimiter.limiter.FixedWindowRateLimiter;
import com.anubhav.ratelimiter.limiter.SlidingWindowRateLimiter;
import com.anubhav.ratelimiter.limiter.TokenBucketRateLimiter;
import com.anubhav.ratelimiter.model.RateLimitResult;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class RateLimiterService {

    private final FixedWindowRateLimiter fixedWindowRateLimiter;
    private final SlidingWindowRateLimiter slidingWindowRateLimiter;
    private final TokenBucketRateLimiter tokenBucketRateLimiter;
    private final RateLimiterProperties properties;
    private final RestTemplate restTemplate;

    public RateLimiterService(
            FixedWindowRateLimiter fixedWindowRateLimiter,
            SlidingWindowRateLimiter slidingWindowRateLimiter,
            TokenBucketRateLimiter tokenBucketRateLimiter,
            RateLimiterProperties properties
    ) {
        this.fixedWindowRateLimiter = fixedWindowRateLimiter;
        this.slidingWindowRateLimiter = slidingWindowRateLimiter;
        this.tokenBucketRateLimiter = tokenBucketRateLimiter;
        this.properties = properties;
        this.restTemplate = new RestTemplate();
    }

    private double getMetricsMultiplier() {
        try {
            Map<String, Object> response = restTemplate.getForObject("http://localhost:8000/metrics-multiplier", Map.class);
            if (response != null && response.containsKey("multiplier")) {
                Object val = response.get("multiplier");
                if (val instanceof Number) {
                    return ((Number) val).doubleValue();
                }
            }
        } catch (Exception e) {
            // ML Service down, fail open to normal limit
            return 1.0;
        }
        return 1.0;
    }

    public RateLimitResult allowRequest(
            String clientId,
            String algorithm
    ) {
        // 1. Get Base Limit
        int baseLimit = properties.getMaxRequests();
        
        // 2. Fetch ML Multiplier based on server metrics
        double multiplier = getMetricsMultiplier();
        
        // 3. Calculate Effective Limit
        int effectiveLimit = Math.max(1, (int) (baseLimit * multiplier));

        return switch (algorithm.toLowerCase()) {
            case "fixed" -> fixedWindowRateLimiter.allowRequest(clientId, effectiveLimit);
            case "sliding" -> slidingWindowRateLimiter.allowRequest(clientId, effectiveLimit);
            case "token-bucket" -> tokenBucketRateLimiter.allowRequest(clientId, effectiveLimit);
            default -> throw new IllegalArgumentException("Unknown rate limiting algorithm: " + algorithm);
        };
    }
}