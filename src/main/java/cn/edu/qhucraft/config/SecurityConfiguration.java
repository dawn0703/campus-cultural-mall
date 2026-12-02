package cn.edu.qhucraft.config;

import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.auth.AuthService;
import cn.edu.qhucraft.auth.SessionAccountFilter;
import cn.edu.qhucraft.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import java.io.IOException;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   ObjectMapper objectMapper,
                                                   SecurityContextRepository securityContextRepository,
                                                   CsrfTokenRepository csrfTokenRepository,
                                                   SessionAuthenticationStrategy sessionAuthenticationStrategy,
                                                   ObjectProvider<AuthService> authServiceProvider,
                                                   ObjectProvider<ActorDirectory> actorDirectoryProvider,
                                                   Environment environment) throws Exception {
        http
            .csrf(c -> c.csrfTokenRepository(csrfTokenRepository))
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .logout(l -> l.disable())
            .securityContext(sc -> sc.securityContextRepository(securityContextRepository).requireExplicitSave(true))
            .sessionManagement(s -> s.sessionFixation(fx -> fx.migrateSession()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> writeJson(res, objectMapper, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required"))
                .accessDeniedHandler((req, res, ex) -> writeJson(res, objectMapper, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied")))
            .authorizeHttpRequests(a -> {
                if (environment.matchesProfiles("trial")) {
                    a.requestMatchers("/admin", "/admin/**", "/api/v1/admin/**").denyAll();
                }
                a.requestMatchers(HttpMethod.GET, "/", "/login", "/register", "/css/**", "/js/**", "/images/home/**", "/media/**", "/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/csrf", "/api/v1/categories", "/api/v1/product-forms", "/api/v1/storefront-forms", "/api/v1/products/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/shopping-guide").permitAll()
                .requestMatchers("/api/v1/auth/me", "/api/v1/auth/logout").authenticated()
                .requestMatchers("/api/v1/admin/products/**", "/api/v1/admin/skus/**", "/api/v1/admin/categories/**",
                        "/api/v1/admin/pickup-points/**", "/api/v1/admin/pickup-slots/**").hasRole("ADMIN")
                .requestMatchers("/admin/products/**", "/admin/categories/**", "/admin/pickup-points/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/admin/**", "/admin/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/v1/cart/**", "/api/v1/favorites/**", "/api/v1/orders/**", "/api/v1/checkout/**").hasRole("MEMBER")
                .requestMatchers("/cart", "/favorites", "/orders/**", "/checkout").hasRole("MEMBER")
                .requestMatchers("/api/v1/pickup-points/**").authenticated()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().authenticated();
            })
            .requestCache(r -> r.disable())
            .addFilterAfter(new SessionAccountFilter(authServiceProvider, actorDirectoryProvider, securityContextRepository, objectMapper),
                    SecurityContextHolderFilter.class);
        return http.build();
    }

    private static void writeJson(HttpServletResponse res, ObjectMapper mapper, HttpStatus status, String code, String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getWriter(), ApiResponse.error(code, message));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Deliberately disabled: manual API login is used via AuthApiController.
     * This bean exists only to suppress Spring Boot's default generated password.
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Manual API login is used; UserDetailsService is disabled");
        };
    }
}
