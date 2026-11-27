package com.yihanhui.topic.security;

import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {
    private SecurityUtils() {
    }

    public static UserPrincipal currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        throw new BizException(ErrorCode.UNAUTHORIZED, "登录已过期，请重新登录");
    }

    public static Long currentUserId() {
        return currentUser().id();
    }

    public static boolean isAdmin() {
        return currentUser().isAdmin();
    }
}
