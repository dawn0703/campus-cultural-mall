package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.auth.AuthDtos.AuthenticatedUser;
import cn.edu.qhucraft.auth.AuthDtos.LoginRequest;
import cn.edu.qhucraft.auth.AuthDtos.RegisterRequest;
import cn.edu.qhucraft.auth.AuthDtos.UserView;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.security.CurrentSession;
import cn.edu.qhucraft.common.security.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthApiController {

    private final ObjectProvider<AuthService> authServiceProvider;
    private final LoginThrottle loginThrottle;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository;

    public AuthApiController(ObjectProvider<AuthService> authServiceProvider,
                             LoginThrottle loginThrottle,
                             SessionAuthenticationStrategy sessionAuthenticationStrategy,
                             SecurityContextRepository securityContextRepository) {
        this.authServiceProvider = authServiceProvider;
        this.loginThrottle = loginThrottle;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.securityContextRepository = securityContextRepository;
    }

    private AuthService requireService() {
        AuthService service = authServiceProvider.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature("Zhang", "用户认证");
        }
        return service;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserView>> register(@Valid @RequestBody RegisterRequest request) {
        UserView view = requireService().register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(view));
    }

    @PostMapping("/login")
    public ApiResponse<UserView> login(@Valid @RequestBody LoginRequest request,
                                       HttpServletRequest httpRequest,
                                       HttpServletResponse httpResponse) {
        AuthService service = requireService();
        loginThrottle.check(httpRequest.getRemoteAddr());
        AuthenticatedUser authenticated = service.authenticate(request);
        SessionUser principal = authenticated.principal();
        UsernamePasswordAuthenticationToken token = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + principal.role())));
        sessionAuthenticationStrategy.onAuthentication(token, httpRequest, httpResponse);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return ApiResponse.ok(authenticated.view());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, SecurityContextHolder.getContext().getAuthentication());
        SecurityContextHolder.clearContext();
        jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("XSRF-TOKEN", "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserView> me() {
        SessionUser current = CurrentSession.require();
        return ApiResponse.ok(requireService().me(current.id()));
    }
}
