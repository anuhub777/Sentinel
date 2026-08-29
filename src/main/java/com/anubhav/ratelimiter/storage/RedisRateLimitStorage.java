package com.anubhav.ratelimiter.storage;

import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@Primary
public class RedisRateLimitStorage implements RateLimitStorage {

    private static final String KEY_PREFIX = "rate_limit:";
    private static final String SLIDING_WINDOW_PREFIX = "sliding_window:";

    private final StringRedisTemplate redisTemplate;

    public RedisRateLimitStorage(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private String buildKey(String clientId) {
        return KEY_PREFIX + clientId;
    }

    private String buildSlidingWindowKey(String clientId) {
        return SLIDING_WINDOW_PREFIX + clientId;
    }

    // ==================== FIXED WINDOW ====================

    @Override
    public Long increment(String clientId) {
        return redisTemplate.opsForValue().increment(buildKey(clientId));
    }

    @Override
    public void setExpiration(String clientId, long seconds) {
        redisTemplate.expire(
                buildKey(clientId),
                Duration.ofSeconds(seconds)
        );
    }

    @Override
    public Long getTimeToLive(String clientId) {
        return redisTemplate.getExpire(buildKey(clientId));
    }

    // ==================== SLIDING WINDOW ====================

    @Override
    public void addRequest(
            String clientId,
            String requestId,
            long timestamp
    ) {
        redisTemplate.opsForZSet().add(
                buildSlidingWindowKey(clientId),
                requestId,
                timestamp
        );
    }

    @Override
    public void removeExpiredRequests(
            String clientId,
            long timestamp
    ) {
        redisTemplate.opsForZSet().removeRangeByScore(
                buildSlidingWindowKey(clientId),
                0,
                timestamp
        );
    }

    @Override
    public Long countRequests(String clientId) {
        return redisTemplate.opsForZSet()
                .zCard(buildSlidingWindowKey(clientId));
    }

    @Override
    public Long getOldestRequestTimestamp(String clientId) {

        var requests = redisTemplate.opsForZSet()
                .rangeWithScores(
                        buildSlidingWindowKey(clientId),
                        0,
                        0
                );

        if (requests == null || requests.isEmpty()) {
            return null;
        }

        return requests.iterator().next().getScore().longValue();
    }

    // ==================== TOKEN BUCKET ====================

    @Override
    public Double getTokens(String clientId) {

        Object value = redisTemplate.opsForHash()
                .get("token_bucket:" + clientId, "tokens");

        if (value == null) {
            return null;
        }

        return Double.parseDouble(value.toString());
    }

    @Override
    public void saveTokens(String clientId, double tokens) {
        redisTemplate.opsForHash()
                .put(
                        "token_bucket:" + clientId,
                        "tokens",
                        String.valueOf(tokens)
                );
    }

    @Override
    public Long getLastRefillTime(String clientId) {

        Object value = redisTemplate.opsForHash()
                .get("token_bucket:" + clientId, "lastRefillTime");

        if (value == null) {
            return null;
        }

        return Long.parseLong(value.toString());
    }

    @Override
    public void saveLastRefillTime(String clientId, long timestamp) {
        redisTemplate.opsForHash()
                .put(
                        "token_bucket:" + clientId,
                        "lastRefillTime",
                        String.valueOf(timestamp)
                );
    }
}