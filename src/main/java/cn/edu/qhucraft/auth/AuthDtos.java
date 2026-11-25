package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.common.security.SessionUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 40)
            @Pattern(regexp = "[A-Za-z0-9_]{3,40}") String username,
            @NotBlank @Size(min = 8, max = 72, message = "密码须为8～72位") String password,
            @NotBlank @Size(max = 60) String displayName) {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 64) String username,
            @NotBlank @Size(max = 72) String password) {
    }

    public record UserView(long id, String displayName, String role) {
    }

    public record AuthenticatedUser(SessionUser principal, UserView view) {
    }
}
