package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.AuthenticatedUser;
import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;
import cn.edu.qhucraft.auth.persistence.UserMapper;
import cn.edu.qhucraft.auth.persistence.UserRow;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
@Profile("mysql")
public class DatabaseAuthService implements AuthService, ActorDirectory {

    private static final Set<String> ROLES = Set.of("MEMBER", "STAFF", "ADMIN");
    private static final String BAD_CREDENTIALS = "用户名或密码错误";
    private final String dummyHash;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public DatabaseAuthService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public UserView register(RegisterRequest request) {
        String username = normalizeUsername(request.username());
        String displayName = request.displayName().trim();
        if (displayName.isEmpty()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "显示名称不能为空");
        }
        byte[] pwBytes = request.password().getBytes(StandardCharsets.UTF_8);
        if (pwBytes.length > 72) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", "密码过长");
        }
        UserRow row = new UserRow();
        row.setUsername(username);
        row.setPasswordHash(passwordEncoder.encode(request.password()));
        row.setDisplayName(displayName);
        try {
            userMapper.insert(row);
        } catch (DuplicateKeyException ex) {
            throw new DomainException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "用户名已被占用");
        }
        return new UserView(row.getId(), row.getDisplayName(), "MEMBER");
    }

    @Override
    public AuthenticatedUser authenticate(LoginRequest request) {
        String username = normalizeUsername(request.username());
        UserRow row = userMapper.findByUsername(username);
        if (row == null) {
            safeMatches(request.password(), dummyHash);
            throw badCredentials();
        }
        if (!"ACTIVE".equals(row.getStatus())) {
            safeMatches(request.password(), dummyHash);
            throw badCredentials();
        }
        if (!safeMatches(request.password(), row.getPasswordHash())) {
            throw badCredentials();
        }
        if (!isValidRoleAndPoint(row.getRole(), row.getAssignedPickupPointId())) {
            throw badCredentials();
        }
        SessionUser principal = toPrincipal(row);
        UserView view = new UserView(row.getId(), row.getDisplayName(), row.getRole());
        return new AuthenticatedUser(principal, view);
    }

    @Override
    public UserView me(long userId) {
        SessionUser principal = requireActive(userId);
        UserRow row = userMapper.findById(userId);
        if (row == null) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "未登录");
        }
        return new UserView(principal.id(), row.getDisplayName(), principal.role());
    }

    @Override
    public SessionUser requireActive(long id) {
        UserRow row = userMapper.findById(id);
        if (row == null || !"ACTIVE".equals(row.getStatus())) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "未登录");
        }
        if (!isValidRoleAndPoint(row.getRole(), row.getAssignedPickupPointId())) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "未登录");
        }
        return toPrincipal(row);
    }

    private static SessionUser toPrincipal(UserRow row) {
        return new SessionUser(row.getId(), row.getUsername(), row.getRole(), row.getAssignedPickupPointId());
    }

    private static boolean isValidRoleAndPoint(String role, Long point) {
        if (role == null || !ROLES.contains(role)) {
            return false;
        }
        if ("STAFF".equals(role)) {
            return point != null;
        }
        return point == null;
    }

    private boolean safeMatches(String raw, String hash) {
        if (hash == null || hash.isEmpty()) {
            return false;
        }
        try {
            return passwordEncoder.matches(raw, hash);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static DomainException badCredentials() {
        return new DomainException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", BAD_CREDENTIALS);
    }
}
