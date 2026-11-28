package com.example.gateway;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import com.example.gateway.security.JwtAuthenticationFilter;
import com.example.gateway.security.JwtService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import reactor.core.publisher.Mono;

class JwtAuthenticationFilterTests {

    private static final String SECRET = "ThisIsASecretKeyForParkGridPS011Project2026Secure";

    private final JwtService jwtService = new JwtService(SECRET, 3600000L);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    @Test
    void publicAuthEndpointsAreAllowedWithoutToken() {
        for (String path : new String[] {
                "/auth/register",
                "/auth/verify-otp",
                "/auth/resend-otp",
                "/auth/login",
                "/actuator/health"
        }) {
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.post(path).build());
            AtomicBoolean called = new AtomicBoolean(false);
            GatewayFilterChain chain = ex -> {
                called.set(true);
                return Mono.empty();
            };

            filter.filter(exchange, chain).block();
            assertTrue(called.get(), "Expected public access for " + path);
        }
    }

    @Test
    void protectedEndpointRejectsMissingToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/parking/slots").build());
        AtomicBoolean called = new AtomicBoolean(false);

        filter.filter(exchange, ex -> {
            called.set(true);
            return Mono.empty();
        }).block();

        assertFalse(called.get());
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void userCannotCreateSlotOrCallInternalBilling() {
        String userToken = createToken("alice", "USER");

        MockServerWebExchange createSlot = MockServerWebExchange.from(
                MockServerHttpRequest.post("/parking/slots")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .build());
        filter.filter(createSlot, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.FORBIDDEN, createSlot.getResponse().getStatusCode());

        String adminToken = createToken("admin", "ADMIN");
        MockServerWebExchange internalBilling = MockServerWebExchange.from(
                MockServerHttpRequest.put("/billing/internal/bookings/1/amount")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .build());
        filter.filter(internalBilling, ex -> Mono.empty()).block();
        assertEquals(HttpStatus.FORBIDDEN, internalBilling.getResponse().getStatusCode());
    }

    @Test
    void validTokenReplacesSpoofedIdentityHeaders() {
        String userToken = createToken("alice", "USER");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                        .header("X-Username", "spoofed-user")
                        .header("X-Role", "ADMIN")
                        .build());

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        filter.filter(exchange, ex -> {
            forwarded.set(ex);
            return Mono.empty();
        }).block();

        assertNotNull(forwarded.get());
        assertEquals("alice", forwarded.get().getRequest().getHeaders().getFirst("X-Username"));
        assertEquals("USER", forwarded.get().getRequest().getHeaders().getFirst("X-Role"));
    }

    private String createToken(String username, String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject(username)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 60_000))
                .signWith(key)
                .compact();
    }
}
