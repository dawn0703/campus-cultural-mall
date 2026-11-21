package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.common.security.SessionUser;

/**
 * Read-only directory of active accounts usable by order services.
 * Implementations must not depend on other modules' persistence.
 */
public interface ActorDirectory {
    SessionUser requireActive(long id);
}
