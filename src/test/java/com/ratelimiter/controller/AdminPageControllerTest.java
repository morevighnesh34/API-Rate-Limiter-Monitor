package com.ratelimiter.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.ratelimiter.dao.AdminUserDao;
import com.ratelimiter.dao.RateLimitRuleDao;
import com.ratelimiter.dao.TrafficLogDao;
import com.ratelimiter.dto.ClientStatusResponse;
import com.ratelimiter.model.AdminUser;
import com.ratelimiter.model.RateLimitRule;
import com.ratelimiter.model.TrafficLog;
import com.ratelimiter.service.AdminAuthService;
import com.ratelimiter.service.AdminControlService;
import com.ratelimiter.store.InMemoryRateLimitStore;
import com.ratelimiter.store.RateLimitStore;
import com.ratelimiter.util.TrafficLogAnalytics;
import com.ratelimiter.web.AuthenticatedAdmin;
import com.ratelimiter.web.DashboardSummaryBean;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(controllers = {AuthController.class, DashboardController.class, PortalController.class})
@Import({
        AdminAuthService.class,
        AdminControlService.class,
        InMemoryRateLimitStore.class,
        TrafficLogAnalytics.class
})
class AdminPageControllerTest {

    private static final String SEEDED_ADMIN_HASH =
            "pbkdf2_sha256$120000$1MLeHFJTCs2UeyfEal31tA==$rG1S7WXeiC9XdVo3CikMZD6Mi3i4IcAlZf2nzVDr9ys=";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RateLimitStore<String> rateLimitStore;

    @MockitoBean
    private AdminUserDao adminUserDao;

    @MockitoBean
    private RateLimitRuleDao rateLimitRuleDao;

    @MockitoBean
    private TrafficLogDao trafficLogDao;

    @BeforeEach
    void resetStore() {
        rateLimitStore.resetAll();
    }

    @Test
    void loginStoresAuthenticatedAdminInSessionAndRedirectsToDashboard() throws Exception {
        when(adminUserDao.findByUsername("admin")).thenReturn(Optional.of(seededAdmin()));

        MvcResult result = mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "Admin@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        Object sessionValue = session.getAttribute(AdminAuthService.SESSION_ADMIN_KEY);
        assertInstanceOf(AuthenticatedAdmin.class, sessionValue);
        assertEquals("Vighnesh More", ((AuthenticatedAdmin) sessionValue).getDisplayName());
        verify(adminUserDao).updateLastLogin("admin");
    }

    @Test
    void invalidPasswordReturnsLoginViewWithError() throws Exception {
        when(adminUserDao.findByUsername("admin")).thenReturn(Optional.of(seededAdmin()));

        mockMvc.perform(post("/login")
                        .param("username", "admin")
                        .param("password", "wrong-password"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(request().attribute("error", "Invalid username or password"));

        verify(adminUserDao, never()).updateLastLogin("admin");
    }

    @Test
    void unauthenticatedDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void portalLoadsPubliclyWithoutAdminLogin() throws Exception {
        mockMvc.perform(get("/portal"))
                .andExpect(status().isOk())
                .andExpect(view().name("portal"));
    }

    @Test
    void rootRedirectsBasedOnSessionState() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/").session(authenticatedSession()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"));
    }

    @Test
    void authenticatedDashboardPopulatesSummaryRulesClientsAndLogs() throws Exception {
        rateLimitStore.tryAcquire("viva-demo", 3, 60);
        rateLimitStore.block("blocked-demo");
        rateLimitStore.whitelist("trusted-demo");

        when(trafficLogDao.count()).thenReturn(14L);
        when(trafficLogDao.countByStatus("ALLOWED")).thenReturn(11L);
        when(trafficLogDao.countByStatus("BLOCKED")).thenReturn(3L);
        when(trafficLogDao.findRecent(100)).thenReturn(List.of(
                sampleLog("/api/otp", "viva-demo", "BLOCKED", 429)
        ));
        when(rateLimitRuleDao.findAll()).thenReturn(List.of(sampleRule()));

        MvcResult result = mockMvc.perform(get("/admin/dashboard")
                        .param("status", "BLOCKED")
                        .param("endpoint", "/api/otp")
                        .session(authenticatedSession()))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andReturn();

        DashboardSummaryBean summary = (DashboardSummaryBean) result.getModelAndView()
                .getModel()
                .get("dashboardSummary");
        assertEquals(14L, summary.getTotalRequests());
        assertEquals(11L, summary.getAllowedCount());
        assertEquals(3L, summary.getBlockedCount());
        assertEquals(1, summary.getActiveTrackedClients());

        ClientStatusResponse clientStatus = (ClientStatusResponse) result.getModelAndView()
                .getModel()
                .get("clientStatus");
        assertTrue(clientStatus.getBlockedKeys().contains("blocked-demo"));
        assertTrue(clientStatus.getWhitelistedKeys().contains("trusted-demo"));
        assertEquals("BLOCKED", result.getModelAndView().getModel().get("selectedStatus"));
        assertEquals("/api/otp", result.getModelAndView().getModel().get("selectedEndpoint"));
    }

    @Test
    void logoutInvalidatesSessionAndRedirectsToLogin() throws Exception {
        MockHttpSession session = authenticatedSession();

        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        assertTrue(session.isInvalid());
    }

    private MockHttpSession authenticatedSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                AdminAuthService.SESSION_ADMIN_KEY,
                new AuthenticatedAdmin(1L, "admin", "Vighnesh More")
        );
        return session;
    }

    private AdminUser seededAdmin() {
        AdminUser admin = new AdminUser();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setPasswordHash(SEEDED_ADMIN_HASH);
        admin.setDisplayName("Vighnesh More");
        admin.setEnabled(true);
        return admin;
    }

    private RateLimitRule sampleRule() {
        RateLimitRule rule = new RateLimitRule();
        rule.setId(2L);
        rule.setEndpoint("/api/otp");
        rule.setLimitCount(3);
        rule.setWindowSeconds(60);
        rule.setEnabled(true);
        return rule;
    }

    private TrafficLog sampleLog(String endpoint, String clientKey, String status, int httpStatus) {
        TrafficLog log = new TrafficLog(
                endpoint,
                clientKey,
                "POST",
                status,
                httpStatus,
                3,
                3,
                60,
                "test traffic log"
        );
        log.setId(1L);
        log.setCreatedAt(LocalDateTime.of(2026, 1, 1, 12, 0));
        return log;
    }
}
