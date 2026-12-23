package com.ratelimiter.controller;

import com.ratelimiter.service.AdminAuthService;
import com.ratelimiter.web.AuthenticatedAdmin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

    private static final int SESSION_TIMEOUT_SECONDS = 30 * 60;

    private final AdminAuthService adminAuthService;

    public AuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @GetMapping("/")
    public String root(HttpServletRequest request) {
        return isAuthenticated(request.getSession(false))
                ? "redirect:/admin/dashboard"
                : "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(HttpServletRequest request) {
        return isAuthenticated(request.getSession(false))
                ? "redirect:/admin/dashboard"
                : "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam(required = false) String username,
                        @RequestParam(required = false) String password,
                        HttpServletRequest request) {
        Optional<AuthenticatedAdmin> authenticatedAdmin = adminAuthService.authenticate(username, password);
        if (authenticatedAdmin.isEmpty()) {
            request.setAttribute("error", "Invalid username or password");
            request.setAttribute("username", username == null ? "" : username.trim());
            return "login";
        }

        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            existingSession.invalidate();
        }

        HttpSession session = request.getSession(true);
        session.setAttribute(AdminAuthService.SESSION_ADMIN_KEY, authenticatedAdmin.get());
        session.setMaxInactiveInterval(SESSION_TIMEOUT_SECONDS);
        return "redirect:/admin/dashboard";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login";
    }

    private boolean isAuthenticated(HttpSession session) {
        return session != null && session.getAttribute(AdminAuthService.SESSION_ADMIN_KEY) != null;
    }
}