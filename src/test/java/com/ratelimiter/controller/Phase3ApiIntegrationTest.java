package com.ratelimiter.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ratelimiter.aspect.RateLimitAspect;
import com.ratelimiter.dao.RateLimitRuleDao;
import com.ratelimiter.dao.TrafficLogDao;
import com.ratelimiter.model.RateLimitRule;
import com.ratelimiter.model.TrafficLog;
import com.ratelimiter.service.AdminControlService;
import com.ratelimiter.service.DemoApiService;
import com.ratelimiter.store.InMemoryRateLimitStore;
import com.ratelimiter.store.RateLimitStore;
import com.ratelimiter.util.TrafficLogAnalytics;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {DemoApiController.class, AdminApiController.class})
@Import({
        DemoApiService.class,
        AdminControlService.class,
        RateLimitAspect.class,
        InMemoryRateLimitStore.class,
        TrafficLogAnalytics.class,
        Phase3ApiIntegrationTest.AopTestConfiguration.class
})
class Phase3ApiIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAspectJAutoProxy
    static class AopTestConfiguration {
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RateLimitStore<String> rateLimitStore;

    @MockitoBean
    private RateLimitRuleDao rateLimitRuleDao;

    @MockitoBean
    private TrafficLogDao trafficLogDao;

    @BeforeEach
    void resetRateLimitStore() {
        rateLimitStore.resetAll();
    }

    @Test
    void otpEndpointAllowsThreeRequestsThenReturns429WithMetadata() throws Exception {
        when(rateLimitRuleDao.findByEndpoint("/api/otp"))
                .thenReturn(Optional.of(rule(2L, "/api/otp", 3, 60, true)));

        String otpBody = "{\"destination\":\"student@example.com\"}";
        for (int attempt = 1; attempt <= 3; attempt++) {
            mockMvc.perform(post("/api/otp")
                            .header("X-API-Key", "otp-test-client")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(otpBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(200))
                    .andExpect(jsonPath("$.data.dispatched").value(true))
                    .andExpect(jsonPath("$.data.destination").value("s***@example.com"));
        }

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", "otp-test-client")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Rate limit exceeded for endpoint /api/otp"))
                .andExpect(jsonPath("$.data.endpoint").value("/api/otp"))
                .andExpect(jsonPath("$.data.clientKey").value("otp-test-client"))
                .andExpect(jsonPath("$.data.limit").value(3))
                .andExpect(jsonPath("$.data.windowSeconds").value(60))
                .andExpect(jsonPath("$.data.requestCount").value(3))
                .andExpect(jsonPath("$.data.retryAfterSeconds").isNumber());

        verify(trafficLogDao, times(4)).insert(any(TrafficLog.class));
    }

    @Test
    void adminResetImmediatelyAllowsTheSameClientAgain() throws Exception {
        when(rateLimitRuleDao.findByEndpoint("/api/otp"))
                .thenReturn(Optional.of(rule(2L, "/api/otp", 3, 60, true)));

        String clientKey = "reset-test-client";
        String otpBody = "{\"destination\":\"9876543210\"}";
        for (int attempt = 1; attempt <= 3; attempt++) {
            mockMvc.perform(post("/api/otp")
                            .header("X-API-Key", clientKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(otpBody))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isTooManyRequests());

        mockMvc.perform(post("/api/admin/clients/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientKey\":\"reset-test-client\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.trackedKeys").isArray())
                .andExpect(jsonPath("$.data.blockedKeys").isArray());

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.destination").value("******3210"));
    }

    @Test
    void updatingRuleChangesEnforcedLimitWithoutRestartingApp() throws Exception {
        AtomicReference<RateLimitRule> currentRule = new AtomicReference<>(
                rule(2L, "/api/otp", 3, 60, true)
        );

        when(rateLimitRuleDao.findByEndpoint("/api/otp"))
                .thenAnswer(invocation -> Optional.of(copy(currentRule.get())));
        when(rateLimitRuleDao.findById(2L))
                .thenAnswer(invocation -> Optional.of(copy(currentRule.get())));
        when(rateLimitRuleDao.updateRule(anyString(), anyInt(), anyInt(), anyBoolean()))
                .thenAnswer(invocation -> {
                    currentRule.set(rule(
                            2L,
                            invocation.getArgument(0, String.class),
                            invocation.getArgument(1, Integer.class),
                            invocation.getArgument(2, Integer.class),
                            invocation.getArgument(3, Boolean.class)
                    ));
                    return 1;
                });

        String clientKey = "rule-update-client";
        String otpBody = "{\"destination\":\"student@example.com\"}";

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/rules/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxRequests\":1,\"windowSeconds\":60,\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.limitCount").value(1))
                .andExpect(jsonPath("$.data.windowSeconds").value(60))
                .andExpect(jsonPath("$.data.enabled").value(true));

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.data.limit").value(1));
    }

    @Test
    void adminLogsEndpointFiltersAndSummarizesTrafficLogs() throws Exception {
        TrafficLog blockedOtp = trafficLog(
                "/api/otp",
                "blocked-client",
                "BLOCKED",
                429,
                LocalDateTime.of(2026, 1, 1, 12, 0)
        );
        TrafficLog allowedOtp = trafficLog(
                "/api/otp",
                "allowed-client",
                "ALLOWED",
                200,
                LocalDateTime.of(2026, 1, 1, 11, 0)
        );
        TrafficLog allowedSearch = trafficLog(
                "/api/search",
                "allowed-client",
                "ALLOWED",
                200,
                LocalDateTime.of(2026, 1, 1, 10, 0)
        );

        when(trafficLogDao.findRecent(100))
                .thenReturn(List.of(allowedSearch, allowedOtp, blockedOtp));

        mockMvc.perform(get("/api/admin/logs")
                        .param("status", "BLOCKED")
                        .param("endpoint", "/api/otp"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.logs.length()").value(1))
                .andExpect(jsonPath("$.data.logs[0].clientKey").value("blocked-client"))
                .andExpect(jsonPath("$.data.statusCounts.BLOCKED").value(1))
                .andExpect(jsonPath("$['data']['endpointCounts']['/api/otp']").value(1));
    }

    @Test
    void blockedClientAppearsInStoreAndAdminStatusThenResetRemovesIt() throws Exception {
        when(rateLimitRuleDao.findByEndpoint("/api/otp"))
                .thenReturn(Optional.of(rule(2L, "/api/otp", 1, 60, true)));

        String clientKey = "blocked-status-client";
        String otpBody = "{\"destination\":\"student@example.com\"}";

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/otp")
                        .header("X-API-Key", clientKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(otpBody))
                .andExpect(status().isTooManyRequests());

        assertTrue(rateLimitStore.isBlocked(clientKey));
        assertTrue(rateLimitStore.getBlockedKeys().contains(clientKey));

        mockMvc.perform(get("/api/admin/clients/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blockedKeys[0]").value(clientKey));

        mockMvc.perform(post("/api/admin/clients/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientKey\":\"" + clientKey + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blockedKeys").isEmpty());

        assertFalse(rateLimitStore.isBlocked(clientKey));
        assertFalse(rateLimitStore.getBlockedKeys().contains(clientKey));
    }

    @Test
    void dashboardLiveEndpointReturnsSummaryClientSetsAndFilteredLogs() throws Exception {
        rateLimitStore.tryAcquire(
                "viva-demo",
                RateLimitStore.bucketKey("viva-demo", "/api/otp"),
                3,
                60
        );
        rateLimitStore.block("blocked-demo");
        rateLimitStore.whitelist("trusted-demo");

        when(trafficLogDao.count()).thenReturn(14L);
        when(trafficLogDao.countByStatus("ALLOWED")).thenReturn(11L);
        when(trafficLogDao.countByStatus("BLOCKED")).thenReturn(3L);
        when(trafficLogDao.findRecent(100)).thenReturn(List.of(
                trafficLog("/api/otp", "viva-demo", "BLOCKED", 429,
                        LocalDateTime.of(2026, 1, 1, 12, 0)),
                trafficLog("/api/search", "viva-demo", "ALLOWED", 200,
                        LocalDateTime.of(2026, 1, 1, 11, 0))
        ));

        mockMvc.perform(get("/api/admin/dashboard/live")
                        .param("status", "BLOCKED")
                        .param("endpoint", "/api/otp"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.totalRequests").value(14))
                .andExpect(jsonPath("$.data.allowedCount").value(11))
                .andExpect(jsonPath("$.data.blockedCount").value(3))
                .andExpect(jsonPath("$.data.activeTrackedClients").value(1))
                .andExpect(jsonPath("$.data.trackedKeys[0]").value("viva-demo"))
                .andExpect(jsonPath("$.data.blockedKeys[0]").value("blocked-demo"))
                .andExpect(jsonPath("$.data.whitelistedKeys[0]").value("trusted-demo"))
                .andExpect(jsonPath("$.data.logs.totalCount").value(1))
                .andExpect(jsonPath("$.data.logs.logs[0].clientKey").value("viva-demo"));
    }

    private static RateLimitRule rule(Long id,
                                      String endpoint,
                                      int limitCount,
                                      int windowSeconds,
                                      boolean enabled) {
        RateLimitRule rule = new RateLimitRule();
        rule.setId(id);
        rule.setEndpoint(endpoint);
        rule.setLimitCount(limitCount);
        rule.setWindowSeconds(windowSeconds);
        rule.setEnabled(enabled);
        return rule;
    }

    private static RateLimitRule copy(RateLimitRule source) {
        return rule(
                source.getId(),
                source.getEndpoint(),
                source.getLimitCount(),
                source.getWindowSeconds(),
                source.isEnabled()
        );
    }

    private static TrafficLog trafficLog(String endpoint,
                                         String clientKey,
                                         String status,
                                         int httpStatus,
                                         LocalDateTime createdAt) {
        TrafficLog log = new TrafficLog(
                endpoint,
                clientKey,
                "POST",
                status,
                httpStatus,
                1,
                3,
                60,
                "test log"
        );
        log.setCreatedAt(createdAt);
        return log;
    }
}
