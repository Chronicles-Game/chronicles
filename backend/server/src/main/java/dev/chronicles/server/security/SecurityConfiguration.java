package dev.chronicles.server.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.BadOpaqueTokenException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    OpaqueTokenIntrospector localTokenIntrospector(
            @Value("${chronicles.security.local-token:}") String localToken,
            @Value("${server.address:127.0.0.1}") String bindAddress) {
        // Remote deployment needs the real authentication design, not this dev token.
        if (!"127.0.0.1".equals(bindAddress)) {
            throw new IllegalStateException("Foundation server must bind to 127.0.0.1");
        }
        if (!localToken.isEmpty() && !localToken.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalStateException("CHRONICLES_LOCAL_TOKEN must contain 64 hexadecimal characters");
        }
        byte[] expected = localToken.getBytes(StandardCharsets.US_ASCII);
        return supplied -> {
            if (expected.length == 0 || !supplied.matches("[0-9a-fA-F]{64}")
                    || !MessageDigest.isEqual(expected, supplied.getBytes(StandardCharsets.US_ASCII))) {
                throw new BadOpaqueTokenException("Invalid local credential");
            }
            return new DefaultOAuth2AuthenticatedPrincipal(
                    "local-developer",
                    Map.of("sub", "local-developer"),
                    List.of(new SimpleGrantedAuthority("ROLE_LOCAL_DEVELOPER")));
        };
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, OpaqueTokenIntrospector introspector)
            throws Exception {
        http
                // This temporary configuration uses Authorization headers only:
                // no browser login, cookies or persisted HTTP sessions.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(request -> !"127.0.0.1".equals(request.getRemoteAddr())).denyAll()
                        .requestMatchers(HttpMethod.GET, "/health", "/api/v1/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/dev/security-check").hasRole("LOCAL_DEVELOPER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/dev/ws").hasRole("LOCAL_DEVELOPER")
                        // Gameplay WebSocket stays closed.
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> unauthorized(response))
                        .accessDeniedHandler((request, response, exception) -> forbidden(response)))
                .oauth2ResourceServer(oauth -> oauth
                        .opaqueToken(opaque -> opaque.introspector(introspector))
                        .authenticationEntryPoint((request, response, exception) -> unauthorized(response))
                        .accessDeniedHandler((request, response, exception) -> forbidden(response)));
        return http.build();
    }

    private static void unauthorized(HttpServletResponse response) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        writeError(response, 401, "AUTH_REQUIRED", "Authentication required");
    }

    private static void forbidden(HttpServletResponse response) throws IOException {
        writeError(response, 403, "ACCESS_DENIED", "Access denied");
    }

    private static void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("""
                {"code":"%s","message":"%s","requestId":"%s"}
                """.formatted(code, message, UUID.randomUUID()));
    }
}
