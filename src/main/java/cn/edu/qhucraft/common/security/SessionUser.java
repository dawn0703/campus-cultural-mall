package cn.edu.qhucraft.common.security;

import java.io.Serializable;

public record SessionUser(long id, String username, String role, Long assignedPickupPointId)
        implements Serializable {
}
