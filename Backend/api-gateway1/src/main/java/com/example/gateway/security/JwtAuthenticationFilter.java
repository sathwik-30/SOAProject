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

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        HttpMethod method = exchange.getRequest().getMethod();

        if (HttpMethod.OPTIONS.equals(method)
                || path.startsWith("/auth/register")
                || path.startsWith("/auth/verify-otp")
                || path.startsWith("/auth/resend-otp")
                || path.startsWith("/auth/login")
                || path.startsWith("/actuator/")) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        try {
            String token = authHeader.substring(7);
            String username = jwtService.extractUsername(token);
            String role = jwtService.extractRole(token);

            if (username == null || username.isBlank() || role == null
                    || !jwtService.isTokenValid(token, username)) {
                return unauthorized(exchange);
            }

            final String authenticatedRole = role.toUpperCase();
            if (!isAllowed(path, method, authenticatedRole)) {
                return forbidden(exchange);
            }

            final String authenticatedUsername = username;
            ServerWebExchange trustedExchange = exchange.mutate()
                    .request(request -> request.headers(headers -> {
                        // Never trust client-supplied identity or role headers.
                        headers.remove("X-Username");
                        headers.add("X-Username", authenticatedUsername);
                        headers.remove("X-Role");
                        headers.add("X-Role", authenticatedRole);
                    }))
                    .build();

            return chain.filter(trustedExchange);
        } catch (Exception exception) {
            return unauthorized(exchange);
        }
    }

    private boolean isAllowed(String path, HttpMethod method, String role) {
        boolean admin = "ADMIN".equals(role);
        boolean user = "USER".equals(role);

        if (path.startsWith("/parking/")) {
            if (HttpMethod.GET.equals(method)) return admin || user;
            if (HttpMethod.POST.equals(method) || HttpMethod.PUT.equals(method)
                    || HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method)) return admin;
        }

        if (path.startsWith("/bookings")) {
            if (path.endsWith("/admin-release")) return admin;
            // Creating a booking is a customer action; admins manage records only.
            if (HttpMethod.POST.equals(method)) return user;
            if (HttpMethod.GET.equals(method)) {
                return path.equals("/bookings/my") ? (admin || user) : admin;
            }
            if (HttpMethod.PATCH.equals(method) || HttpMethod.DELETE.equals(method)) return admin;
        }

        if (path.startsWith("/billing")) {
            // This endpoint is reserved for direct service-to-service calls.
            if (path.startsWith("/billing/internal/")) return false;
            if (HttpMethod.GET.equals(method)) {
                return path.equals("/billing/my") ? (admin || user) : admin;
            }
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