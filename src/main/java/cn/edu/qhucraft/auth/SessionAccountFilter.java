package cn.edu.qhucraft.auth;

import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.common.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class SessionAccountFilter extends OncePerRequestFilter {

    private final ObjectProvider<AuthService> authServiceProvider;
    private final ObjectProvider<ActorDirectory> actorDirectoryProvider;
    private final SecurityContextRepository securityContextRepository;
    private final ObjectMapper objectMapper;

    public SessionAccountFilter(ObjectProvider<AuthService> authServiceProvider,
                                ObjectProvider<ActorDirectory> actorDirectoryProvider,
                                SecurityContextRepository securityContextRepository,
                                ObjectMapper objectMapper) {
        this.authServiceProvider = authServiceProvider;
        this.actorDirectoryProvider = actorDirectoryProvider;
        this.securityContextRepository = securityContextRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ActorDirectory directory = actorDirectoryProvider.getIfAvailable();
        if (directory == null) {
            chain.doFilter(request, response);
            return;
        }
        SecurityContext context = SecurityContextHolder.getContext();
        Object principal = context.getAuthentication() == null ? null : context.getAuthentication().getPrincipal();
        if (!(principal instanceof SessionUser sessionUser)) {
            chain.doFilter(request, response);
            return;
        }
        SessionUser refreshed;
        try {
            refreshed = directory.requireActive(sessionUser.id());
        } catch (DomainException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED) invalidate(request, response);
            else unavailable(response);
            return;
        } catch (org.springframework.dao.DataAccessException ex) {
            unavailable(response);
            return;
        }
        UsernamePasswordAuthenticationToken token = UsernamePasswordAuthenticationToken.authenticated(
                refreshed, null, List.of(new SimpleGrantedAuthority("ROLE_" + refreshed.role())));
        SecurityContext newContext = SecurityContextHolder.createEmptyContext();
        newContext.setAuthentication(token);
        SecurityContextHolder.setContext(newContext);
        securityContextRepository.saveContext(newContext, request, response);
        chain.doFilter(request, response);
    }

    private void invalidate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error("UNAUTHENTICATED", "Authentication required"));
    }

    private void unavailable(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error("SERVICE_UNAVAILABLE", "暂时无法验证会话，请稍后重试"));
    }
}
