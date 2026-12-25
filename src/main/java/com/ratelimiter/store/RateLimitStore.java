package com.ratelimiter.store;

import java.util.Set;

public interface RateLimitStore<K> {

    String REASON_ALLOWED = "ALLOWED";
    String REASON_WHITELISTED = "WHITELISTED";
    String REASON_BLOCKED = "BLOCKED";
    String REASON_LIMIT_EXCEEDED = "LIMIT_EXCEEDED";
    String BUCKET_SEPARATOR = "\u001F";

    static String bucketKey(String clientKey, String endpoint) {
        return clientKey + BUCKET_SEPARATOR + endpoint;
    }

    RateLimitDecision tryAcquire(K key, int maxRequests, long windowSeconds);

    default RateLimitDecision tryAcquire(K clientKey,
                                         K scopeKey,
                                         int maxRequests,
                                         long windowSeconds) {
        return tryAcquire(clientKey, maxRequests, windowSeconds);
    }

    void releaseTrace(K key, long windowSeconds);

    default void releaseTrace(K clientKey, K scopeKey, long windowSeconds) {
        releaseTrace(clientKey, windowSeconds);
    }

    int currentRequestCount(K key, long windowSeconds);

    void reset(K key);

    void resetAll();

    boolean isBlocked(K key);

    void block(K key);

    void unblock(K key);

    boolean isWhitelisted(K key);

    void whitelist(K key);

    void unwhitelist(K key);

    Set<K> getTrackedKeys();

    Set<K> getBlockedKeys();

    Set<K> getWhitelistedKeys();

    record RateLimitDecision(boolean allowed,
                             int requestCount,
                             int maxRequests,
                             long windowSeconds,
                             long retryAfterSeconds,
                             String reason) {
    }
}
