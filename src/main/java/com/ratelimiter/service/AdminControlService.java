package com.ratelimiter.service;

import com.ratelimiter.dao.RateLimitRuleDao;
import com.ratelimiter.dao.TrafficLogDao;
import com.ratelimiter.dto.ClientKeyRequest;
import com.ratelimiter.dto.ClientStatusResponse;
import com.ratelimiter.dto.DashboardLiveResponse;
import com.ratelimiter.dto.RuleUpdateRequest;
import com.ratelimiter.dto.TrafficLogsResponse;
import com.ratelimiter.model.RateLimitRule;
import com.ratelimiter.model.TrafficLog;
import com.ratelimiter.store.RateLimitStore;
import com.ratelimiter.util.TrafficLogAnalytics;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AdminControlService {

    private static final int MAX_LOG_QUERY_LIMIT = 500;
    private static final int MAX_CLIENT_KEY_LENGTH = 128;

    private final RateLimitRuleDao rateLimitRuleDao;
    private final TrafficLogDao trafficLogDao;
    private final RateLimitStore<String> rateLimitStore;
    private final TrafficLogAnalytics trafficLogAnalytics;

    public AdminControlService(RateLimitRuleDao rateLimitRuleDao,
                               TrafficLogDao trafficLogDao,
                               RateLimitStore<String> rateLimitStore,
                               TrafficLogAnalytics trafficLogAnalytics) {
        this.rateLimitRuleDao = rateLimitRuleDao;
        this.trafficLogDao = trafficLogDao;
        this.rateLimitStore = rateLimitStore;
        this.trafficLogAnalytics = trafficLogAnalytics;
    }

    public List<RateLimitRule> listRules() {
        return rateLimitRuleDao.findAll();
    }

    public RateLimitRule updateRule(Long id, RuleUpdateRequest request) {
        if (id == null) {
            throw new IllegalArgumentException("Rule id is required");
        }
        if (request == null) {
            throw new IllegalArgumentException("Rule update request body is required");
        }

        RateLimitRule rule = rateLimitRuleDao.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Rate limit rule not found: " + id));

        int maxRequests = request.getMaxRequests() == null
                ? rule.getLimitCount()
                : request.getMaxRequests();
        int windowSeconds = request.getWindowSeconds() == null
                ? rule.getWindowSeconds()
                : request.getWindowSeconds();
        boolean enabled = request.getEnabled() == null
                ? rule.isEnabled()
                : request.getEnabled();

        if (maxRequests <= 0) {
            throw new IllegalArgumentException("maxRequests must be greater than zero");
        }
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be greater than zero");
        }

        int updatedRows = rateLimitRuleDao.updateRule(
                rule.getEndpoint(),
                maxRequests,
                windowSeconds,
                enabled
        );
        if (updatedRows == 0) {
            throw new NoSuchElementException("Rate limit rule not found: " + id);
        }

        rule.setLimitCount(maxRequests);
        rule.setWindowSeconds(windowSeconds);
        rule.setEnabled(enabled);
        return rule;
    }

    public TrafficLogsResponse getLogs(String status, String endpoint, String clientKey, int limit) {
        int normalizedLimit = Math.max(1, Math.min(limit, MAX_LOG_QUERY_LIMIT));
        List<TrafficLog> recentLogs = trafficLogDao.findRecent(normalizedLimit);

        List<TrafficLog> filteredLogs = trafficLogAnalytics.filterMatching(
                recentLogs,
                log -> matchesFilters(log, status, endpoint, clientKey)
        );
        List<TrafficLog> sortedLogs = trafficLogAnalytics.sortNewestFirst(filteredLogs);
        Map<String, Long> statusCounts = trafficLogAnalytics.countByStatus(sortedLogs);
        Map<String, Long> endpointCounts = trafficLogAnalytics.countByEndpoint(sortedLogs);

        return new TrafficLogsResponse(
                sortedLogs,
                statusCounts,
                endpointCounts,
                sortedLogs.size()
        );
    }

    public DashboardLiveResponse getLiveDashboard(String status, String endpoint, int limit) {
        TrafficLogsResponse logs = getLogs(status, endpoint, null, limit);
        Set<String> trackedKeys = rateLimitStore.getTrackedKeys();
        Set<String> blockedKeys = rateLimitStore.getBlockedKeys();
        Set<String> whitelistedKeys = rateLimitStore.getWhitelistedKeys();

        return new DashboardLiveResponse(
                trafficLogDao.count(),
                trafficLogDao.countByStatus("ALLOWED"),
                trafficLogDao.countByStatus("BLOCKED"),
                trackedKeys.size(),
                trackedKeys,
                blockedKeys,
                whitelistedKeys,
                logs
        );
    }

    public int clearLogs() {
        return trafficLogDao.clearAll();
    }

    public ClientStatusResponse resetClient(ClientKeyRequest request) {
        String clientKey = requireClientKey(request);
        rateLimitStore.reset(clientKey);
        return getClientStatus();
    }

    public ClientStatusResponse whitelistClient(ClientKeyRequest request) {
        String clientKey = requireClientKey(request);
        rateLimitStore.whitelist(clientKey);
        return getClientStatus();
    }

    public ClientStatusResponse removeFromWhitelist(ClientKeyRequest request) {
        String clientKey = requireClientKey(request);
        rateLimitStore.unwhitelist(clientKey);
        return getClientStatus();
    }

    public ClientStatusResponse getClientStatus() {
        return new ClientStatusResponse(
                rateLimitStore.getTrackedKeys(),
                rateLimitStore.getBlockedKeys(),
                rateLimitStore.getWhitelistedKeys()
        );
    }

    private String requireClientKey(ClientKeyRequest request) {
        if (request == null || !StringUtils.hasText(request.getClientKey())) {
            throw new IllegalArgumentException("clientKey is required");
        }
        String clientKey = request.getClientKey().trim();
        if (clientKey.length() > MAX_CLIENT_KEY_LENGTH) {
            throw new IllegalArgumentException("clientKey must be 128 characters or fewer");
        }
        return clientKey;
    }

    private boolean matchesFilters(TrafficLog log, String status, String endpoint, String clientKey) {
        return matchesIgnoreCase(log.getStatus(), status)
                && matchesIgnoreCase(log.getEndpoint(), endpoint)
                && matchesIgnoreCase(log.getClientKey(), clientKey);
    }

    private boolean matchesIgnoreCase(String actualValue, String filterValue) {
        if (!StringUtils.hasText(filterValue)) {
            return true;
        }
        return actualValue != null && actualValue.equalsIgnoreCase(filterValue.trim());
    }
}
