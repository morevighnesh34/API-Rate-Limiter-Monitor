package com.ratelimiter.web;

import com.ratelimiter.model.AdminUser;
import java.io.Serializable;

public class AuthenticatedAdmin implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String displayName;

    public AuthenticatedAdmin() {
    }

    public AuthenticatedAdmin(Long id, String username, String displayName) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
    }

    public static AuthenticatedAdmin from(AdminUser user) {
        return new AuthenticatedAdmin(user.getId(), user.getUsername(), user.getDisplayName());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
}