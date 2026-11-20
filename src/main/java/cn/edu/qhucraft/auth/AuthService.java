package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;

/**
 * Contract only. No implementation bean is provided in this scaffold.
 * TODO(owner Zhang): implement DB-backed registration, password hashing,
 * session establishment and role assignment with real transactions.
 */
public interface AuthService {
    UserView register(RegisterRequest request);

    UserView login(LoginRequest request);

    void logout();

    UserView me();
}
