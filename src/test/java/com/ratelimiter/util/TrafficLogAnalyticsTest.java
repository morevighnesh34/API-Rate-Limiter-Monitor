package com.ratelimiter.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ratelimiter.model.TrafficLog;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrafficLogAnalyticsTest {

    @Test
    void summarizesWildcardCollectionsWithLambdaExpressions() {
        List<? extends TrafficLog> logs = List.of(
                new TestTrafficLog("/api/login", "BLOCKED", 429),
                new TestTrafficLog("/api/login", "ALLOWED", 200),
                new TestTrafficLog("/api/search", "ALLOWED", 200),
                new TestTrafficLog("/api/search", "ALLOWED", 200),
                new TestTrafficLog("/api/otp", "BLOCKED", 429)
        );

        Map<String, Long> byStatus = TrafficLogAnalytics.countByStatus(logs);
        assertEquals(3L, byStatus.get("ALLOWED"));
        assertEquals(2L, byStatus.get("BLOCKED"));

        Map<String, Long> byEndpoint = TrafficLogAnalytics.countByEndpoint(logs);
        assertEquals(2L, byEndpoint.get("/api/login"));
        assertEquals(2L, byEndpoint.get("/api/search"));
        assertEquals(1L, byEndpoint.get("/api/otp"));

        long blockedCount = TrafficLogAnalytics.countMatching(
                logs,
                log -> "BLOCKED".equals(log.getStatus())
        );
        assertEquals(2L, blockedCount);

        List<TrafficLog> allowedSearchLogs = TrafficLogAnalytics.filterMatching(
                logs,
                log -> "/api/search".equals(log.getEndpoint()) && "ALLOWED".equals(log.getStatus())
        );
        assertEquals(2, allowedSearchLogs.size());
        assertTrue(allowedSearchLogs.stream().allMatch(log -> log.getHttpStatus() == 200));
    }

    @Test
    void preservesSubtypeCollectionsWhenFiltering() {
        List<TestTrafficLog> logs = List.of(
                new TestTrafficLog("/api/export", "ALLOWED", 200),
                new TestTrafficLog("/api/export", "BLOCKED", 429)
        );

        List<TestTrafficLog> allowedLogs = TrafficLogAnalytics.filterMatching(
                logs,
                log -> "ALLOWED".equals(log.getStatus())
        );

        assertEquals(1, allowedLogs.size());
        assertEquals("/api/export", allowedLogs.get(0).getEndpoint());
        assertEquals(1L, TrafficLogAnalytics.countByStatus(logs).get("BLOCKED"));
        assertTrue(TrafficLogAnalytics.filterMatching(logs, null).isEmpty());
    }

    @Test
    void sortsTrafficLogsNewestFirstWithLambdaComparator() {
        TestTrafficLog oldest = new TestTrafficLog("/api/oldest", "ALLOWED", 200);
        oldest.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));

        TestTrafficLog newest = new TestTrafficLog("/api/newest", "BLOCKED", 429);
        newest.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));

        TestTrafficLog middle = new TestTrafficLog("/api/middle", "ALLOWED", 200);
        middle.setCreatedAt(LocalDateTime.of(2026, 1, 1, 11, 0));

        List<TestTrafficLog> sorted = TrafficLogAnalytics.sortNewestFirst(
                List.of(oldest, newest, middle)
        );

        assertEquals("/api/newest", sorted.get(0).getEndpoint());
        assertEquals("/api/middle", sorted.get(1).getEndpoint());
        assertEquals("/api/oldest", sorted.get(2).getEndpoint());
    }

    private static final class TestTrafficLog extends TrafficLog {

        private TestTrafficLog(String endpoint, String status, int httpStatus) {
            super(endpoint, "client-1", "GET", status, httpStatus, 1, 5, 60, "test");
        }
    }
}