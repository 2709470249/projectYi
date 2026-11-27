package com.yihanhui.topic.security;

public record UserPrincipal(Long id, String username, String displayName, String role) {
    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
