package com.ratelimiter.controller;

import com.ratelimiter.dto.ApiResponse;
import com.ratelimiter.dto.ClientKeyRequest;
import com.ratelimiter.dto.ClientStatusResponse;
import com.ratelimiter.dto.DashboardLiveResponse;
import com.ratelimiter.dto.RuleUpdateRequest;
import com.ratelimiter.dto.TrafficLogsResponse;
import com.ratelimiter.model.RateLimitRule;
import com.ratelimiter.service.AdminControlService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;

@RestController
@RequestMapping("/api/admin")
public class AdminApiController {

    private final AdminControlService adminControlService;

    public AdminApiController(AdminControlService adminControlService) {
        this.adminControlService = adminControlService;
    }

    @GetMapping("/rules")
    public ApiResponse<List<RateLimitRule>> getRules() {
        return ApiResponse.success(
                "Rate limit rules loaded",
                adminControlService.listRules()
        );
    }

    @PutMapping("/rules/{id}")
    public ApiResponse<RateLimitRule> updateRule(@PathVariable Long id,
                                                 @RequestBody RuleUpdateRequest request) {
        return ApiResponse.success(
                "Rate limit rule updated",
                adminControlService.updateRule(id, request)
        );
    }

    @GetMapping("/logs")
    public ApiResponse<TrafficLogsResponse> getLogs(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String endpoint,
            @RequestParam(required = false) String clientKey,
            @RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.success(
                "Traffic logs loaded",
                adminControlService.getLogs(status, endpoint, clientKey, limit)
        );
    }

    @DeleteMapping("/logs")
    public ApiResponse<Map<String, Object>> clearLogs() {
        int clearedCount = adminControlService.clearLogs();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("clearedCount", clearedCount);
        data.put("message", "Traffic logs cleared");
        return ApiResponse.success("Traffic logs cleared", data);
    }

    @PostMapping("/clients/reset")
    public ApiResponse<ClientStatusResponse> resetClient(@RequestBody ClientKeyRequest request) {
        return ApiResponse.success(
                "Client rate-limit state reset",
                adminControlService.resetClient(request)
        );
    }

    @PostMapping("/clients/whitelist")
    public ApiResponse<ClientStatusResponse> whitelistClient(@RequestBody ClientKeyRequest request) {
        return ApiResponse.success(
                "Client key added to whitelist",
                adminControlService.whitelistClient(request)
        );
    }

    @DeleteMapping("/clients/whitelist")
    public ApiResponse<ClientStatusResponse> removeFromWhitelist(@RequestBody ClientKeyRequest request) {
        return ApiResponse.success(
                "Client key removed from whitelist",
                adminControlService.removeFromWhitelist(request)
        );
    }

    @GetMapping("/clients/status")
    public ApiResponse<ClientStatusResponse> getClientStatus() {
        return ApiResponse.success(
                "Client status loaded",
                adminControlService.getClientStatus()
        );
    }

    @GetMapping("/dashboard/live")
    public ApiResponse<DashboardLiveResponse> getDashboardLive(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String endpoint,
            @RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.success(
                "Live dashboard state loaded",
                adminControlService.getLiveDashboard(
                        normalizeFilter(status),
                        normalizeFilter(endpoint),
                        limit
                )
        );
    }

    private String normalizeFilter(String value) {
        if (!StringUtils.hasText(value) || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return value.trim();
    }
}
