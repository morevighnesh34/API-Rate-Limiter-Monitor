package com.ratelimiter.dto;

import java.time.Instant;
import java.util.Set;

public class DashboardLiveResponse {

    private long totalRequests;
    private long allowedCount;
    private long blockedCount;
    private int activeTrackedClients;
    private Set<String> trackedKeys = Set.of();
    private Set<String> blockedKeys = Set.of();
    private Set<String> whitelistedKeys = Set.of();
    private TrafficLogsResponse logs = new TrafficLogsResponse();
    private Instant refreshedAt = Instant.now();

    public DashboardLiveResponse() {
    }

    public DashboardLiveResponse(long totalRequests,
                                 long allowedCount,
                                 long blockedCount,
                                 int activeTrackedClients,
                                 Set<String> trackedKeys,
                                 Set<String> blockedKeys,
                                 Set<String> whitelistedKeys,
                                 TrafficLogsResponse logs) {
        this.totalRequests = totalRequests;
        this.allowedCount = allowedCount;
        this.blockedCount = blockedCount;
        this.activeTrackedClients = activeTrackedClients;
        this.trackedKeys = trackedKeys == null ? Set.of() : trackedKeys;
        this.blockedKeys = blockedKeys == null ? Set.of() : blockedKeys;
        this.whitelistedKeys = whitelistedKeys == null ? Set.of() : whitelistedKeys;
        this.logs = logs == null ? new TrafficLogsResponse() : logs;
        this.refreshedAt = Instant.now();
    }

    public long getTotalRequests() {
        return totalRequests;
    }

    public void setTotalRequests(long totalRequests) {
        this.totalRequests = totalRequests;
    }

    public long getAllowedCount() {
        return allowedCount;
    }

    public void setAllowedCount(long allowedCount) {
        this.allowedCount = allowedCount;
    }

    public long getBlockedCount() {
        return blockedCount;
    }

    public void setBlockedCount(long blockedCount) {
        this.blockedCount = blockedCount;
    }

    public int getActiveTrackedClients() {
        return activeTrackedClients;
    }

    public void setActiveTrackedClients(int activeTrackedClients) {
        this.activeTrackedClients = activeTrackedClients;
    }

    public Set<String> getTrackedKeys() {
        return trackedKeys;
    }

    public void setTrackedKeys(Set<String> trackedKeys) {
        this.trackedKeys = trackedKeys == null ? Set.of() : trackedKeys;
    }

    public Set<String> getBlockedKeys() {
        return blockedKeys;
    }

    public void setBlockedKeys(Set<String> blockedKeys) {
        this.blockedKeys = blockedKeys == null ? Set.of() : blockedKeys;
    }

    public Set<String> getWhitelistedKeys() {
        return whitelistedKeys;
    }

    public void setWhitelistedKeys(Set<String> whitelistedKeys) {
        this.whitelistedKeys = whitelistedKeys == null ? Set.of() : whitelistedKeys;
    }

    public TrafficLogsResponse getLogs() {
        return logs;
    }

    public void setLogs(TrafficLogsResponse logs) {
        this.logs = logs == null ? new TrafficLogsResponse() : logs;
    }

    public Instant getRefreshedAt() {
        return refreshedAt;
    }

    public void setRefreshedAt(Instant refreshedAt) {
        this.refreshedAt = refreshedAt == null ? Instant.now() : refreshedAt;
    }
}
