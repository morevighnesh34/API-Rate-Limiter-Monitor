package com.ratelimiter.web;

import java.io.Serializable;

public class DashboardSummaryBean implements Serializable {

    private static final long serialVersionUID = 1L;

    private long totalRequests;
    private long allowedCount;
    private long blockedCount;
    private int activeTrackedClients;

    public DashboardSummaryBean() {
    }

    public DashboardSummaryBean(long totalRequests,
                                long allowedCount,
                                long blockedCount,
                                int activeTrackedClients) {
        this.totalRequests = totalRequests;
        this.allowedCount = allowedCount;
        this.blockedCount = blockedCount;
        this.activeTrackedClients = activeTrackedClients;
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
}