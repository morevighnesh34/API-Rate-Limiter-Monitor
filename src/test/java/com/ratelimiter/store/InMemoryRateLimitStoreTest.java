package com.ratelimiter.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class InMemoryRateLimitStoreTest {

    private static final String CLIENT_KEY = "203.0.113.10";

    @Test
    void usesSlidingWindowAndEvictsExpiredTimestampsWithLambda() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);

        RateLimitStore.RateLimitDecision first = store.tryAcquire(CLIENT_KEY, 2, 10);
        assertTrue(first.allowed());
        assertEquals(1, first.requestCount());
        assertEquals(RateLimitStore.REASON_ALLOWED, first.reason());

        clock.advanceSeconds(6);
        RateLimitStore.RateLimitDecision second = store.tryAcquire(CLIENT_KEY, 2, 10);
        assertTrue(second.allowed());
        assertEquals(2, second.requestCount());

        RateLimitStore.RateLimitDecision blocked = store.tryAcquire(CLIENT_KEY, 2, 10);
        assertFalse(blocked.allowed());
        assertEquals(2, blocked.requestCount());
        assertEquals(RateLimitStore.REASON_LIMIT_EXCEEDED, blocked.reason());
        assertEquals(4L, blocked.retryAfterSeconds());
        assertEquals(2, store.currentRequestCount(CLIENT_KEY, 10));

        clock.advanceSeconds(4);
        assertEquals(1, store.currentRequestCount(CLIENT_KEY, 10));

        RateLimitStore.RateLimitDecision afterExpiry = store.tryAcquire(CLIENT_KEY, 2, 10);
        assertTrue(afterExpiry.allowed());
        assertEquals(2, afterExpiry.requestCount());

        clock.advanceSeconds(6);
        assertEquals(1, store.currentRequestCount(CLIENT_KEY, 10));
    }

    @Test
    void managesWhitelistAndBlocklistSets() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);

        store.whitelist("partner-key");
        assertTrue(store.isWhitelisted("partner-key"));
        assertTrue(store.getWhitelistedKeys().contains("partner-key"));
        assertFalse(store.isBlocked("partner-key"));

        RateLimitStore.RateLimitDecision whitelisted = store.tryAcquire("partner-key", 1, 60);
        assertTrue(whitelisted.allowed());
        assertEquals(RateLimitStore.REASON_WHITELISTED, whitelisted.reason());
        assertTrue(store.tryAcquire("partner-key", 1, 60).allowed());

        store.block("partner-key");
        assertTrue(store.isBlocked("partner-key"));
        assertTrue(store.getBlockedKeys().contains("partner-key"));
        assertFalse(store.isWhitelisted("partner-key"));

        RateLimitStore.RateLimitDecision blocked = store.tryAcquire("partner-key", 1, 60);
        assertFalse(blocked.allowed());
        assertEquals(RateLimitStore.REASON_BLOCKED, blocked.reason());

        store.unblock("partner-key");
        assertFalse(store.isBlocked("partner-key"));

        RateLimitStore.RateLimitDecision allowed = store.tryAcquire("partner-key", 1, 60);
        assertTrue(allowed.allowed());
        assertEquals(RateLimitStore.REASON_ALLOWED, allowed.reason());

        store.block("198.51.100.7");
        assertTrue(store.isBlocked("198.51.100.7"));

        store.whitelist("198.51.100.7");
        assertFalse(store.isBlocked("198.51.100.7"));
        assertTrue(store.isWhitelisted("198.51.100.7"));

        store.unwhitelist("198.51.100.7");
        assertFalse(store.isWhitelisted("198.51.100.7"));
    }

    @Test
    void resetsSingleKeysAndAllState() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);

        store.tryAcquire("limited-key", 5, 60);
        assertEquals(1, store.currentRequestCount("limited-key", 60));
        assertTrue(store.getTrackedKeys().contains("limited-key"));
        store.reset("limited-key");
        assertEquals(0, store.currentRequestCount("limited-key", 60));
        assertFalse(store.getTrackedKeys().contains("limited-key"));

        store.block("blocked-key");
        store.reset("blocked-key");
        assertFalse(store.isBlocked("blocked-key"));

        store.block("another-blocked-key");
        store.whitelist("trusted-key");
        store.tryAcquire("limited-key", 5, 60);

        store.resetAll();

        assertFalse(store.isBlocked("another-blocked-key"));
        assertFalse(store.isWhitelisted("trusted-key"));
        assertTrue(store.getTrackedKeys().isEmpty());
        assertTrue(store.getBlockedKeys().isEmpty());
        assertTrue(store.getWhitelistedKeys().isEmpty());
        assertEquals(0, store.currentRequestCount("limited-key", 60));
    }

    @Test
    void autoBlockExpiresAndClearsBlockedSet() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);
        String clientKey = "auto-block-client";

        assertTrue(store.tryAcquire(clientKey, 1, 10).allowed());
        RateLimitStore.RateLimitDecision blocked = store.tryAcquire(clientKey, 1, 10);
        assertFalse(blocked.allowed());
        assertEquals(RateLimitStore.REASON_LIMIT_EXCEEDED, blocked.reason());
        assertTrue(store.isBlocked(clientKey));
        assertTrue(store.getBlockedKeys().contains(clientKey));

        RateLimitStore.RateLimitDecision stillBlocked = store.tryAcquire(clientKey, 1, 10);
        assertFalse(stillBlocked.allowed());
        assertEquals(RateLimitStore.REASON_BLOCKED, stillBlocked.reason());
        assertTrue(stillBlocked.retryAfterSeconds() <= 10);

        clock.advanceSeconds(10);
        assertFalse(store.isBlocked(clientKey));
        assertTrue(store.getBlockedKeys().isEmpty());
        assertTrue(store.tryAcquire(clientKey, 1, 10).allowed());
    }

    @Test
    void raisingLimitImmediatelyClearsAutoBlock() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);
        String clientKey = "limit-increase-client";
        String scopeKey = RateLimitStore.bucketKey(clientKey, "/api/otp");

        assertTrue(store.tryAcquire(clientKey, scopeKey, 1, 60).allowed());
        RateLimitStore.RateLimitDecision blocked = store.tryAcquire(clientKey, scopeKey, 1, 60);
        assertFalse(blocked.allowed());
        assertTrue(store.isBlocked(clientKey));

        RateLimitStore.RateLimitDecision raised = store.tryAcquire(clientKey, scopeKey, 2, 60);
        assertTrue(raised.allowed());
        assertEquals(2, raised.requestCount());
        assertFalse(store.isBlocked(clientKey));
    }

    @Test
    void keepsEndpointWindowsIndependentForSameClientAndResetClearsAll() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        InMemoryRateLimitStore store = new InMemoryRateLimitStore(clock);
        String clientKey = "multi-endpoint-client";
        String otpScope = RateLimitStore.bucketKey(clientKey, "/api/otp");
        String searchScope = RateLimitStore.bucketKey(clientKey, "/api/search");

        assertTrue(store.tryAcquire(clientKey, otpScope, 1, 60).allowed());
        assertTrue(store.tryAcquire(clientKey, searchScope, 5, 60).allowed());
        assertEquals(1, store.currentRequestCount(searchScope, 60));
        assertFalse(store.tryAcquire(clientKey, otpScope, 1, 60).allowed());
        assertTrue(store.isBlocked(clientKey));

        store.reset(clientKey);
        assertFalse(store.isBlocked(clientKey));
        assertTrue(store.getTrackedKeys().isEmpty());
        assertTrue(store.tryAcquire(clientKey, otpScope, 1, 60).allowed());
    }

    private static final class MutableClock extends Clock {

        private Instant currentInstant;
        private final ZoneId zone;

        private MutableClock(Instant currentInstant) {
            this(currentInstant, ZoneOffset.UTC);
        }

        private MutableClock(Instant currentInstant, ZoneId zone) {
            this.currentInstant = currentInstant;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(currentInstant, zone);
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }

        void advanceSeconds(long seconds) {
            currentInstant = currentInstant.plusSeconds(seconds);
        }
    }
}
