package cn.edu.qhucraft.config;

import cn.edu.qhucraft.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import java.io.IOException;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        CookieCsrfTokenRepository csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        http
            .csrf(c -> c.csrfTokenRepository(csrf))
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .logout(l -> l.disable())
            .sessionManagement(s -> s.sessionFixation(fx -> fx.migrateSession()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> writeJson(res, objectMapper, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required"))
                .accessDeniedHandler((req, res, ex) -> writeJson(res, objectMapper, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied")))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.GET, "/", "/login", "/register", "/css/**", "/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/csrf", "/api/v1/categories", "/api/v1/product-forms", "/api/v1/products/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                .requestMatchers("/api/v1/auth/me", "/api/v1/auth/logout").authenticated()
                .requestMatchers("/api/v1/admin/products/**", "/api/v1/admin/skus/**", "/api/v1/admin/categories/**",
                        "/api/v1/admin/pickup-points/**", "/api/v1/admin/pickup-slots/**").hasRole("ADMIN")
                .requestMatchers("/admin/products/**", "/admin/pickup-points/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/admin/**", "/admin/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/api/v1/cart/**", "/api/v1/favorites/**", "/api/v1/orders/**").hasRole("MEMBER")
                .requestMatchers("/api/v1/pickup-points/**").authenticated()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().authenticated())
            .requestCache(r -> r.disable());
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
     * Placeholder until real DB-backed login is implemented by the auth owner.
     * Always throws so no default/generated credentials exist.
     */
    @Bean
    public UserDetailsService userDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Login not implemented yet");
        };
    }
}
