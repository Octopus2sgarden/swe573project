package org.indigenouscrafts.platform.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.util.WebUtils;
import jakarta.servlet.http.Cookie;
import org.indigenouscrafts.platform.auth.AuthController;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/health", "/api/health", "/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login", "/api/auth/logout").permitAll()
                        // Guests can browse crafts and the vocabularies, but not change anything (#33).
                        .requestMatchers(HttpMethod.GET, "/api/crafts", "/api/crafts/*",
                                "/api/categories", "/api/materials", "/api/techniques", "/api/tools",
                                "/api/colors", "/api/regions", "/api/periods", "/api/images/*",
                                "/api/crafts/*/favorite", "/api/crafts/*/comments", "/api/users/*", "/api/users/*/crafts").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt
                        .jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
    @Bean
    BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();

                return request -> {
            // On public auth endpoints (login, register, logout) we ignore the cookie.
            // Otherwise an expired cookie left in the browser would make Spring reject
            // the request with 401 before login even runs. /me still needs the cookie.
            String path = request.getRequestURI();
            if (path.startsWith("/api/auth/") && !path.equals("/api/auth/me")) {
                return null;
            }
            Cookie cookie = WebUtils.getCookie(request, AuthController.AUTH_COOKIE);
            if (cookie != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
            return headerResolver.resolve(request);   // curl with a Bearer header still works
        };
    }
}