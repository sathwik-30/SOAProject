package com.example.gateway.security;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthenticationFilter implements GlobalFilter {
    private final JwtService jwtService;
    public JwtAuthenticationFilter(JwtService jwtService) { this.jwtService = jwtService; }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        HttpMethod method = exchange.getRequest().getMethod();

        if (path.equals("/auth/register") || path.equals("/auth/login")
                || path.equals("/auth/verify-otp") || path.equals("/auth/resend-otp")
                || path.startsWith("/actuator/")) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return unauthorized(exchange);

        try {
            String token = authHeader.substring(7).trim();
            String username = jwtService.extractUsername(token);
            String role = jwtService.extractRole(token);
            if (username == null || username.isBlank() || role == null
                    || !jwtService.isTokenValid(token, username)) return unauthorized(exchange);

            String authenticatedRole = role.toUpperCase(java.util.Locale.ROOT);
            if (!isAllowed(path, method, authenticatedRole)) return forbidden(exchange);

            ServerWebExchange trustedExchange = exchange.mutate().request(request ->
                    request.headers(headers -> {
                        headers.remove("X-Username");
                        headers.add("X-Username", username);
                        headers.remove("X-Role");
                        headers.add("X-Role", authenticatedRole);
                    })).build();
            return chain.filter(trustedExchange);
        } catch (Exception exception) {
            return unauthorized(exchange);
        }
    }

    private boolean isAllowed(String path, HttpMethod method, String role) {
        boolean admin = "ADMIN".equals(role), user = "USER".equals(role);
        if (path.startsWith("/parking/")) {
            if (HttpMethod.GET.equals(method)) return admin || user;
            if (HttpMethod.POST.equals(method) || HttpMethod.PUT.equals(method)
                    || HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method)) return admin;
        }
        if (path.startsWith("/bookings")) {
            if (path.endsWith("/admin-release")) return admin;
            if (HttpMethod.POST.equals(method)) return user;
            if (HttpMethod.GET.equals(method)) return path.equals("/bookings/my") ? (admin || user) : admin;
            if (HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method)) return admin;
        }
        if (path.startsWith("/billing")) {
            if (path.startsWith("/billing/internal/")) return false;
            if (HttpMethod.GET.equals(method)) return path.equals("/billing/my") ? (admin || user) : admin;
            if (HttpMethod.POST.equals(method) || HttpMethod.PUT.equals(method)
                    || HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method)) return admin;
        }
        return false;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }
    private Mono<Void> forbidden(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
        return exchange.getResponse().setComplete();
    }
}