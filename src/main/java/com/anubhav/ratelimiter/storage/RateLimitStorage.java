package com.anubhav.ratelimiter.storage;

public interface RateLimitStorage {

    // Fixed Window
    Long increment(String clientId);

    void setExpiration(String clientId, long seconds);

    Long getTimeToLive(String clientId);

    // Sliding Window
    void addRequest(String clientId, String requestId, long timestamp);

    void removeExpiredRequests(String clientId, long timestamp);

    Long countRequests(String clientId);

    Long getOldestRequestTimestamp(String clientId);

    // Token Bucket
    Double getTokens(String clientId);

    void saveTokens(String clientId, double tokens);

    Long getLastRefillTime(String clientId);

    void saveLastRefillTime(String clientId, long timestamp);
}