package com.ratelimiter.store;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryRateLimitStore implements RateLimitStore<String> {

    private final Map<String, List<Long>> requestTimestamps = new ConcurrentHashMap<>();
    private final Map<String, Long> bucketWindows = new ConcurrentHashMap<>();
    private final Set<String> blockedKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> blockedUntil = new ConcurrentHashMap<>();
    private final Map<String, String> blockedScopes = new ConcurrentHashMap<>();
    private final Set<String> whitelistedKeys = ConcurrentHashMap.newKeySet();
    private final Clock clock;

    public InMemoryRateLimitStore() {
        this(Clock.systemUTC());
    }

    InMemoryRateLimitStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public RateLimitDecision tryAcquire(String key, int maxRequests, long windowSeconds) {
        return tryAcquire(key, key, maxRequests, windowSeconds);
    }

    @Override
    public RateLimitDecision tryAcquire(String key,
                                        String scopeKey,
                                        int maxRequests,
                                        long windowSeconds) {
        validateKey(key);
        validateKey(scopeKey);
        validateLimits(maxRequests, windowSeconds);

        long now = clock.millis();
        long windowMillis = windowSeconds * 1000L;
        bucketWindows.put(scopeKey, windowSeconds);

        if (whitelistedKeys.contains(key)) {
            return new RateLimitDecision(
                    true,
                    currentRequestCount(scopeKey, windowSeconds),
                    maxRequests,
                    windowSeconds,
                    0L,
                    RateLimitStore.REASON_WHITELISTED
            );
        }

        List<Long> timestamps = requestTimestamps.computeIfAbsent(scopeKey, ignored -> new ArrayList<>());
        synchronized (timestamps) {
            evictExpired(timestamps, now - windowMillis);

            if (blockedKeys.contains(key)) {
                Long blockedExpiry = blockedUntil.get(key);
                if (blockedExpiry != null && blockedExpiry <= now) {
                    clearBlock(key);
                } else if (scopeKey.equals(blockedScopes.get(key))
                        && timestamps.size() < maxRequests) {
                    clearBlock(key);
                } else {
                    long retryAfter = blockedExpiry == null
                            ? Math.max(1L, windowSeconds)
                            : Math.max(1L, (blockedExpiry - now + 999L) / 1000L);
                    return new RateLimitDecision(
                            false,
                            timestamps.size(),
                            maxRequests,
                            windowSeconds,
                            retryAfter,
                            RateLimitStore.REASON_BLOCKED
                    );
                }
            }

            if (timestamps.size() >= maxRequests) {
                long retryAfter = retryAfterSeconds(timestamps, now, windowMillis);
                blockedKeys.add(key);
                blockedUntil.put(key, now + retryAfter * 1000L);
                blockedScopes.put(key, scopeKey);
                return new RateLimitDecision(
                        false,
                        timestamps.size(),
                        maxRequests,
                        windowSeconds,
                        retryAfter,
                        RateLimitStore.REASON_LIMIT_EXCEEDED
                );
            }

            clearBlock(key);
            timestamps.add(now);
            return new RateLimitDecision(
                    true,
                    timestamps.size(),
                    maxRequests,
                    windowSeconds,
                    0L,
                    RateLimitStore.REASON_ALLOWED
            );
        }
    }

    @Override
    public void releaseTrace(String key, long windowSeconds) {
        releaseTrace(key, key, windowSeconds);
    }

    @Override
    public void releaseTrace(String key, String scopeKey, long windowSeconds) {
        validateKey(key);
        validateKey(scopeKey);
        validateWindow(windowSeconds);
        List<Long> timestamps = requestTimestamps.get(scopeKey);
        if (timestamps == null) {
            return;
        }
        synchronized (timestamps) {
            evictExpired(timestamps, clock.millis() - windowSeconds * 1000L);
            if (timestamps.isEmpty()) {
                requestTimestamps.remove(scopeKey);
                bucketWindows.remove(scopeKey);
            } else {
                bucketWindows.put(scopeKey, windowSeconds);
            }
        }
    }

    @Override
    public int currentRequestCount(String key, long windowSeconds) {
        validateKey(key);
        validateWindow(windowSeconds);

        List<Long> timestamps = requestTimestamps.get(key);
        if (timestamps == null) {
            return 0;
        }

        long cutoffMillis = clock.millis() - windowSeconds * 1000L;
        synchronized (timestamps) {
            evictExpired(timestamps, cutoffMillis);
            return timestamps.size();
        }
    }

    @Override
    public void reset(String key) {
        validateKey(key);
        String prefix = key + RateLimitStore.BUCKET_SEPARATOR;
        requestTimestamps.keySet().removeIf(scope -> scope.equals(key) || scope.startsWith(prefix));
        bucketWindows.keySet().removeIf(scope -> scope.equals(key) || scope.startsWith(prefix));
        clearBlock(key);
    }

    @Override
    public void resetAll() {
        requestTimestamps.clear();
        bucketWindows.clear();
        blockedKeys.clear();
        blockedUntil.clear();
        blockedScopes.clear();
        whitelistedKeys.clear();
    }

    @Override
    public boolean isBlocked(String key) {
        validateKey(key);
        Long expiresAt = blockedUntil.get(key);
        if (expiresAt != null && expiresAt <= clock.millis()) {
            clearBlock(key);
        }
        return blockedKeys.contains(key);
    }

    @Override
    public void block(String key) {
        validateKey(key);
        whitelistedKeys.remove(key);
        blockedKeys.add(key);
        blockedUntil.remove(key);
        blockedScopes.remove(key);
    }

    @Override
    public void unblock(String key) {
        validateKey(key);
        clearBlock(key);
    }

    @Override
    public boolean isWhitelisted(String key) {
        validateKey(key);
        return whitelistedKeys.contains(key);
    }

    @Override
    public void whitelist(String key) {
        validateKey(key);
        clearBlock(key);
        whitelistedKeys.add(key);
    }

    @Override
    public void unwhitelist(String key) {
        validateKey(key);
        whitelistedKeys.remove(key);
    }

    @Override
    public Set<String> getTrackedKeys() {
        long now = clock.millis();
        TreeSet<String> tracked = new TreeSet<>();
        List<String> emptyScopes = new ArrayList<>();

        requestTimestamps.forEach((scopeKey, timestamps) -> {
            Long windowSeconds = bucketWindows.get(scopeKey);
            synchronized (timestamps) {
                if (windowSeconds != null) {
                    evictExpired(timestamps, now - windowSeconds * 1000L);
                }
                if (timestamps.isEmpty()) {
                    emptyScopes.add(scopeKey);
                } else {
                    tracked.add(clientKeyFromScope(scopeKey));
                }
            }
        });
        emptyScopes.forEach(scopeKey -> {
            requestTimestamps.remove(scopeKey);
            bucketWindows.remove(scopeKey);
        });
        return Collections.unmodifiableSet(tracked);
    }

    @Override
    public Set<String> getBlockedKeys() {
        long now = clock.millis();
        blockedUntil.forEach((key, expiresAt) -> {
            if (expiresAt <= now) {
                clearBlock(key);
            }
        });
        return Collections.unmodifiableSet(new TreeSet<>(blockedKeys));
    }

    @Override
    public Set<String> getWhitelistedKeys() {
        return Collections.unmodifiableSet(new TreeSet<>(whitelistedKeys));
    }

    private void evictExpired(List<Long> timestamps, long cutoffMillis) {
        timestamps.removeIf(timestamp -> timestamp <= cutoffMillis);
    }

    private void clearBlock(String key) {
        blockedKeys.remove(key);
        blockedUntil.remove(key);
        blockedScopes.remove(key);
    }

    private String clientKeyFromScope(String scopeKey) {
        int separatorIndex = scopeKey.indexOf(RateLimitStore.BUCKET_SEPARATOR);
        return separatorIndex >= 0 ? scopeKey.substring(0, separatorIndex) : scopeKey;
    }

    private long retryAfterSeconds(List<Long> timestamps, long now, long windowMillis) {
        if (timestamps.isEmpty()) {
            return 1L;
        }
        long retryAt = timestamps.get(0) + windowMillis;
        long remainingMillis = Math.max(1L, retryAt - now);
        return Math.max(1L, (remainingMillis + 999L) / 1000L);
    }

    private void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Client key must not be blank");
        }
    }

    private void validateLimits(int maxRequests, long windowSeconds) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be greater than zero");
        }
        validateWindow(windowSeconds);
    }

    private void validateWindow(long windowSeconds) {
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be greater than zero");
        }
    }
}
