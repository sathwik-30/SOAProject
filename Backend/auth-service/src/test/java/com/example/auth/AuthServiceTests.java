package com.example.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.auth.dto.LoginRequest;
import com.example.auth.dto.RegisterRequest;
import com.example.auth.dto.VerifyOtpRequest;
import com.example.auth.entity.PendingRegistration;
import com.example.auth.entity.User;
import com.example.auth.repository.PendingRegistrationRepository;
import com.example.auth.repository.UserRepository;
import com.example.auth.security.JwtService;
import com.example.auth.service.AuthService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {

    @Mock
    private UserRepository users;

    @Mock
    private PendingRegistrationRepository pendingUsers;

    @Mock
    private JavaMailSender mailSender;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService(
            "ThisIsASecretKeyForParkGridPS011Project2026Secure", 3600000L);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, pendingUsers, encoder, jwtService, mailSender);
        ReflectionTestUtils.setField(authService, "sender", "noreply@example.com");
        ReflectionTestUtils.setField(authService, "mailPassword", "app-password");
    }

    @Test
    void registerSendsOtpAndVerifyOtpCreatesVerifiedUser() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername("alice");
        register.setEmail("Alice@Example.com");
        register.setPassword("secret123");

        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(users.existsByUsername("alice")).thenReturn(false);
        when(pendingUsers.findByEmail("alice@example.com")).thenReturn(Optional.empty());
        when(pendingUsers.existsByUsername("alice")).thenReturn(false);

        String response = authService.register(register);
        assertTrue(response.contains("Verification OTP sent"));

        ArgumentCaptor<PendingRegistration> pendingCaptor = ArgumentCaptor.forClass(PendingRegistration.class);
        verify(pendingUsers).save(pendingCaptor.capture());
        PendingRegistration savedPending = pendingCaptor.getValue();

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        String body = mailCaptor.getValue().getText();
        assertNotNull(body);
        String otp = body.replaceAll("(?s).*Your ParkGrid verification OTP is: (\\d{6}).*", "$1");
        assertEquals(6, otp.length());

        when(pendingUsers.findByEmail("alice@example.com")).thenReturn(Optional.of(savedPending));
        when(users.existsByUsername("alice")).thenReturn(false);
        when(users.existsByEmail("alice@example.com")).thenReturn(false);

        VerifyOtpRequest verifyRequest = new VerifyOtpRequest();
        verifyRequest.setEmail("alice@example.com");
        verifyRequest.setOtp(otp);

        String verifyMsg = authService.verifyOtp(verifyRequest);
        assertTrue(verifyMsg.contains("Account created successfully"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(users).save(userCaptor.capture());
        assertEquals("alice", userCaptor.getValue().getUsername());
        assertEquals("USER", userCaptor.getValue().getRole());
        assertTrue(userCaptor.getValue().isEmailVerified());
        verify(pendingUsers).delete(savedPending);
    }

    @Test
    void loginRejectsUnverifiedUserAndIssuesJwtForVerifiedUser() {
        User unverified = new User("bob", encoder.encode("password123"), "USER");
        unverified.setEmail("bob@example.com");
        unverified.setEmailVerified(false);

        when(users.findByUsername("bob")).thenReturn(Optional.of(unverified));
        LoginRequest req = new LoginRequest();
        req.setUsername("bob");
        req.setPassword("password123");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authService.login(req));
        assertTrue(ex.getMessage().contains("Email verification is required"));

        unverified.setEmailVerified(true);
        String token = authService.login(req);
        assertEquals("bob", jwtService.extractUsername(token));
        assertEquals("USER", jwtService.extractRole(token));
    }

    @Test
    void registerCannotBypassOtpResendCooldown() {
        RegisterRequest register = new RegisterRequest();
        register.setUsername("alice");
        register.setEmail("alice@example.com");
        register.setPassword("secret123");

        PendingRegistration pending = new PendingRegistration();
        pending.setEmail("alice@example.com");
        pending.setUsername("alice");
        pending.setLastSentAt(LocalDateTime.now());

        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(users.existsByUsername("alice")).thenReturn(false);
        when(pendingUsers.findByEmail("alice@example.com")).thenReturn(Optional.of(pending));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authService.register(register));
        assertTrue(ex.getMessage().contains("60 seconds"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(pendingUsers, never()).save(any(PendingRegistration.class));
    }

    @Test
    void verifyOtpRejectsExpiredOtp() {
        PendingRegistration pending = new PendingRegistration();
        pending.setEmail("carol@example.com");
        pending.setUsername("carol");
        pending.setPassword(encoder.encode("password123"));
        pending.setOtpHash(encoder.encode("123456"));
        pending.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        pending.setLastSentAt(LocalDateTime.now().minusMinutes(6));
        pending.setAttempts(0);

        when(pendingUsers.findByEmail("carol@example.com")).thenReturn(Optional.of(pending));

        VerifyOtpRequest req = new VerifyOtpRequest();
        req.setEmail("carol@example.com");
        req.setOtp("123456");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authService.verifyOtp(req));
        assertTrue(ex.getMessage().contains("expired"));
        verify(users, never()).save(any());
    }
}
