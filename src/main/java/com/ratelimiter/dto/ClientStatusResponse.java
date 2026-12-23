package com.ratelimiter.dto;

import java.util.Set;

public class ClientStatusResponse {

    private Set<String> trackedKeys = Set.of();
    private Set<String> blockedKeys = Set.of();
    private Set<String> whitelistedKeys = Set.of();

    public ClientStatusResponse() {
    }

    public ClientStatusResponse(Set<String> trackedKeys,
                                Set<String> blockedKeys,
                                Set<String> whitelistedKeys) {
        this.trackedKeys = trackedKeys == null ? Set.of() : trackedKeys;
        this.blockedKeys = blockedKeys == null ? Set.of() : blockedKeys;
        this.whitelistedKeys = whitelistedKeys == null ? Set.of() : whitelistedKeys;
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
}