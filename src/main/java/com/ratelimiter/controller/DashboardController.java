package com.ratelimiter.controller;

import com.ratelimiter.dao.TrafficLogDao;
import com.ratelimiter.dto.TrafficLogsResponse;
import com.ratelimiter.service.AdminAuthService;
import com.ratelimiter.service.AdminControlService;
import com.ratelimiter.store.RateLimitStore;
import com.ratelimiter.web.DashboardSummaryBean;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
public class DashboardController {

    private static final int DEFAULT_LOG_LIMIT = 100;
    private static final String FILTER_ALL = "ALL";

    private final AdminControlService adminControlService;
    private final TrafficLogDao trafficLogDao;
    private final RateLimitStore<String> rateLimitStore;

    public DashboardController(AdminControlService adminControlService,
                               TrafficLogDao trafficLogDao,
                               RateLimitStore<String> rateLimitStore) {
        this.adminControlService = adminControlService;
        this.trafficLogDao = trafficLogDao;
        this.rateLimitStore = rateLimitStore;
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) String status,
                            @RequestParam(required = false) String endpoint,
                            @RequestParam(defaultValue = "100") int limit,
                            HttpServletRequest request,
                            Model model) {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(AdminAuthService.SESSION_ADMIN_KEY) == null) {
            return "redirect:/login";
        }

        String selectedStatus = normalizeStatus(status);
        String selectedEndpoint = StringUtils.hasText(endpoint) ? endpoint.trim() : FILTER_ALL;

        TrafficLogsResponse logResponse = adminControlService.getLogs(
                FILTER_ALL.equals(selectedStatus) ? null : selectedStatus,
                FILTER_ALL.equals(selectedEndpoint) ? null : selectedEndpoint,
                null,
                limit
        );

        DashboardSummaryBean summary = new DashboardSummaryBean(
                trafficLogDao.count(),
                trafficLogDao.countByStatus("ALLOWED"),
                trafficLogDao.countByStatus("BLOCKED"),
                rateLimitStore.getTrackedKeys().size()
        );

        model.addAttribute("dashboardSummary", summary);
        model.addAttribute("rules", adminControlService.listRules());
        model.addAttribute("logs", logResponse.getLogs());
        model.addAttribute("clientStatus", adminControlService.getClientStatus());
        model.addAttribute("selectedStatus", selectedStatus);
        model.addAttribute("selectedEndpoint", selectedEndpoint);
        return "dashboard";
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status) || FILTER_ALL.equalsIgnoreCase(status.trim())) {
            return FILTER_ALL;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return "ALLOWED".equals(normalized) || "BLOCKED".equals(normalized)
                ? normalized
                : FILTER_ALL;
    }
}