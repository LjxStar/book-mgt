package com.bookmgt.utils;

import com.bookmgt.common.BizException;
import com.bookmgt.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {
    private SecurityUtils() {
    }

    public static UserPrincipal getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal user ? user : null;
    }

    public static long id() {
        UserPrincipal user = getCurrentUser();
        if (user == null) {
            throw new BizException("请先登录");
        }
        return user.getId();
    }
}
