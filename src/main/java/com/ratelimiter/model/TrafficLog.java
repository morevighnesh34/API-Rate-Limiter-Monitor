package com.ratelimiter.model;

import java.time.LocalDateTime;

public class TrafficLog {

    private Long id;
    private String endpoint;
    private String clientKey;
    private String requestMethod;
    private String status;
    private int httpStatus;
    private int requestCount;
    private Integer limitCount;
    private Integer windowSeconds;
    private String message;
    private LocalDateTime createdAt;

    public TrafficLog() {
    }

    public TrafficLog(String endpoint,
                      String clientKey,
                      String requestMethod,
                      String status,
                      int httpStatus,
                      int requestCount,
                      Integer limitCount,
                      Integer windowSeconds,
                      String message) {
        this.endpoint = endpoint;
        this.clientKey = clientKey;
        this.requestMethod = requestMethod;
        this.status = status;
        this.httpStatus = httpStatus;
        this.requestCount = requestCount;
        this.limitCount = limitCount;
        this.windowSeconds = windowSeconds;
        this.message = message;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getClientKey() {
        return clientKey;
    }

    public void setClientKey(String clientKey) {
        this.clientKey = clientKey;
    }

    public String getRequestMethod() {
        return requestMethod;
    }

    public void setRequestMethod(String requestMethod) {
        this.requestMethod = requestMethod;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public void setHttpStatus(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int getRequestCount() {
        return requestCount;
    }

    public void setRequestCount(int requestCount) {
        this.requestCount = requestCount;
    }

    public Integer getLimitCount() {
        return limitCount;
    }

    public void setLimitCount(Integer limitCount) {
        this.limitCount = limitCount;
    }

    public Integer getWindowSeconds() {
        return windowSeconds;
    }

    public void setWindowSeconds(Integer windowSeconds) {
        this.windowSeconds = windowSeconds;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}