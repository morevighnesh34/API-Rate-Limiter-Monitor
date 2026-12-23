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
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class InMemoryRateLimitStore implements RateLimitStore<String> {

    private final Map<String, List<Long>> requestTimestamps = new ConcurrentHashMap<>();
    private final Set<String> blockedKeys = ConcurrentHashMap.newKeySet();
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
        validateKey(key);
        validateLimits(maxRequests, windowSeconds);

        long now = clock.millis();
        long windowMillis = windowSeconds * 1000L;

        if (whitelistedKeys.contains(key)) {
            return new RateLimitDecision(
                    true,
                    currentRequestCount(key, windowSeconds),
                    maxRequests,
                    windowSeconds,
                    0L,
                    RateLimitStore.REASON_WHITELISTED
            );
        }

        List<Long> timestamps = requestTimestamps.computeIfAbsent(key, ignored -> new ArrayList<>());
        synchronized (timestamps) {
            evictExpired(timestamps, now - windowMillis);

            if (blockedKeys.contains(key)) {
                return new RateLimitDecision(
                        false,
                        timestamps.size(),
                        maxRequests,
                        windowSeconds,
                        Math.max(1L, windowSeconds),
                        RateLimitStore.REASON_BLOCKED
                );
            }

            if (timestamps.size() >= maxRequests) {
                return new RateLimitDecision(
                        false,
                        timestamps.size(),
                        maxRequests,
                        windowSeconds,
                        retryAfterSeconds(timestamps, now, windowMillis),
                        RateLimitStore.REASON_LIMIT_EXCEEDED
                );
            }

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
        requestTimestamps.remove(key);
        blockedKeys.remove(key);
    }

    @Override
    public void resetAll() {
        requestTimestamps.clear();
        blockedKeys.clear();
        whitelistedKeys.clear();
    }

    @Override
    public boolean isBlocked(String key) {
        validateKey(key);
        return blockedKeys.contains(key);
    }

    @Override
    public void block(String key) {
        validateKey(key);
        whitelistedKeys.remove(key);
        blockedKeys.add(key);
    }

    @Override
    public void unblock(String key) {
        validateKey(key);
        blockedKeys.remove(key);
    }

    @Override
    public boolean isWhitelisted(String key) {
        validateKey(key);
        return whitelistedKeys.contains(key);
    }

    @Override
    public void whitelist(String key) {
        validateKey(key);
        blockedKeys.remove(key);
        whitelistedKeys.add(key);
    }

    @Override
    public void unwhitelist(String key) {
        validateKey(key);
        whitelistedKeys.remove(key);
    }

    @Override
    public Set<String> getTrackedKeys() {
        TreeSet<String> tracked = requestTimestamps.entrySet().stream()
                .filter(entry -> {
                    synchronized (entry.getValue()) {
                        return !entry.getValue().isEmpty();
                    }
                })
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
        return Collections.unmodifiableSet(tracked);
    }

    @Override
    public Set<String> getBlockedKeys() {
        return Collections.unmodifiableSet(new TreeSet<>(blockedKeys));
    }

    @Override
    public Set<String> getWhitelistedKeys() {
        return Collections.unmodifiableSet(new TreeSet<>(whitelistedKeys));
    }

    private void evictExpired(List<Long> timestamps, long cutoffMillis) {
        timestamps.removeIf(timestamp -> timestamp <= cutoffMillis);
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