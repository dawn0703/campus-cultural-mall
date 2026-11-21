package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.AuthenticatedUser;
import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;

public interface AuthService {
    UserView register(RegisterRequest request);

    AuthenticatedUser authenticate(LoginRequest request);

    UserView me(long userId);
}
