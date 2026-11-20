package cn.edu.qhucraft.common.security;

import cn.edu.qhucraft.common.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Resolves the authenticated SessionUser. Fails 401 on unexpected principals;
 * never grants a fallback role. Ownership checks belong in future services.
 */
public final class CurrentSession {
    private CurrentSession() {
    }

    public static SessionUser require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof SessionUser user)) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required");
        }
        return user;
    }
}
