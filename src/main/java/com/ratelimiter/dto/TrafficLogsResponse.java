package com.ratelimiter.dto;

import com.ratelimiter.model.TrafficLog;
import java.util.List;
import java.util.Map;

public class TrafficLogsResponse {

    private List<TrafficLog> logs = List.of();
    private Map<String, Long> statusCounts = Map.of();
    private Map<String, Long> endpointCounts = Map.of();
    private long totalCount;

    public TrafficLogsResponse() {
    }

    public TrafficLogsResponse(List<TrafficLog> logs,
                               Map<String, Long> statusCounts,
                               Map<String, Long> endpointCounts,
                               long totalCount) {
        this.logs = logs == null ? List.of() : logs;
        this.statusCounts = statusCounts == null ? Map.of() : statusCounts;
        this.endpointCounts = endpointCounts == null ? Map.of() : endpointCounts;
        this.totalCount = totalCount;
    }

    public List<TrafficLog> getLogs() {
        return logs;
    }

    public void setLogs(List<TrafficLog> logs) {
        this.logs = logs == null ? List.of() : logs;
    }

    public Map<String, Long> getStatusCounts() {
        return statusCounts;
    }

    public void setStatusCounts(Map<String, Long> statusCounts) {
        this.statusCounts = statusCounts == null ? Map.of() : statusCounts;
    }

    public Map<String, Long> getEndpointCounts() {
        return endpointCounts;
    }

    public void setEndpointCounts(Map<String, Long> endpointCounts) {
        this.endpointCounts = endpointCounts == null ? Map.of() : endpointCounts;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(long totalCount) {
        this.totalCount = totalCount;
    }
}