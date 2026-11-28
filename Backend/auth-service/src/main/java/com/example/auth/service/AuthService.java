package com.example.auth.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.auth.dto.LoginRequest;
import com.example.auth.dto.RegisterRequest;
import com.example.auth.dto.VerifyOtpRequest;
import com.example.auth.entity.PendingRegistration;
import com.example.auth.entity.User;
import com.example.auth.repository.PendingRegistrationRepository;
import com.example.auth.repository.UserRepository;
import com.example.auth.security.JwtService;

@Service
public class AuthService {
    private final UserRepository users;
    private final PendingRegistrationRepository pendingUsers;
    private final PasswordEncoder encoder;
    private final JwtService jwtService;
    private final JavaMailSender mailSender;
    private final SecureRandom random = new SecureRandom();
    @Value("${spring.mail.username:}") private String sender;

    public AuthService(UserRepository users, PendingRegistrationRepository pendingUsers,
            PasswordEncoder encoder, JwtService jwtService, JavaMailSender mailSender) {
        this.users=users; this.pendingUsers=pendingUsers; this.encoder=encoder;
        this.jwtService=jwtService; this.mailSender=mailSender;
    }

    @Transactional
    public String register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        // A verified account can never be registered again with the same email.
        if (users.existsByEmail(email)) {
            throw new RuntimeException("Email already registered. Please log in.");
        }
        if (users.existsByUsername(username)) {
            throw new RuntimeException("Username already exists. Please choose another username.");
        }

        // Allow the same person to request a fresh OTP for an existing pending
        // registration instead of getting stuck with an unusable pending row.
        PendingRegistration pending = pendingUsers.findByEmail(email)
                .orElseGet(PendingRegistration::new);

        if (pendingUsers.existsByUsername(username)
                && (pending.getId() == null || !username.equals(pending.getUsername()))) {
            throw new RuntimeException("Username is already used by another pending registration.");
        }

        pending.setEmail(email);
        pending.setUsername(username);
        pending.setPassword(encoder.encode(request.getPassword()));

        // Generate and persist the OTP hash/expiry before sending the email.
        // If SMTP fails, the transaction rolls back and no user account is created.
        sendOtp(pending);
        pendingUsers.save(pending);

        return "Verification OTP sent to " + mask(email)
                + ". Your account will be created only after you enter the correct OTP.";
    }

    @Transactional
    public String resendOtp(String rawEmail) {
        String email=rawEmail.trim().toLowerCase();
        PendingRegistration p=pendingUsers.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("No pending registration found"));
        if (p.getLastSentAt()!=null && p.getLastSentAt().plusSeconds(60).isAfter(LocalDateTime.now()))
            throw new RuntimeException("Please wait 60 seconds before requesting another OTP");
        sendOtp(p); pendingUsers.save(p); return "A new OTP has been sent.";
    }

    @Transactional(noRollbackFor = RuntimeException.class)
    public String verifyOtp(VerifyOtpRequest request) {
        String email=request.getEmail().trim().toLowerCase();
        PendingRegistration p=pendingUsers.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("No pending registration found"));
        if (p.getExpiresAt().isBefore(LocalDateTime.now()))
            throw new RuntimeException("OTP expired. Please register again.");
        if (p.getAttempts()>=5) throw new RuntimeException("Too many incorrect attempts. Register again.");
        if (!encoder.matches(request.getOtp(),p.getOtpHash())) {
            p.setAttempts(p.getAttempts()+1); pendingUsers.save(p);
            throw new RuntimeException("Incorrect OTP");
        }
        if (users.existsByUsername(p.getUsername()) || users.existsByEmail(email))
            throw new RuntimeException("Username or email already registered");
        User u=new User(p.getUsername(),p.getPassword(),"USER");
        u.setEmail(email); u.setEmailVerified(true); users.save(u); pendingUsers.delete(p);
        return "Email verified. Account created successfully. You can now log in.";
    }

    public String login(LoginRequest request) {
        User u=users.findByUsername(request.getUsername().trim())
                .orElseThrow(() -> new RuntimeException("Invalid username or password"));
        if (!encoder.matches(request.getPassword(),u.getPassword()))
            throw new RuntimeException("Invalid username or password");
        if (u.getEmail()!=null && !u.isEmailVerified())
            throw new RuntimeException("Please verify your email before logging in");
        return jwtService.generateToken(u.getUsername(),u.getRole());
    }

    private void sendOtp(PendingRegistration p) {
        if (sender == null || sender.isBlank()) {
            throw new RuntimeException("Email sender is not configured. Set MAIL_USERNAME and MAIL_PASSWORD, then restart Auth Service.");
        }

        String otp = String.format("%06d", random.nextInt(1_000_000));

        // Store only a BCrypt hash of the OTP; never store the plain code.
        p.setOtpHash(encoder.encode(otp));
        p.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        p.setLastSentAt(LocalDateTime.now());
        p.setAttempts(0);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(p.getEmail());
        message.setSubject("ParkGrid email verification OTP");
        message.setText("Hello " + p.getUsername()
                + ",\n\nYour ParkGrid verification OTP is: " + otp
                + "\n\nThis code expires in 5 minutes. Enter this code on the ParkGrid registration page to create your account."
                + "\nDo not share this code with anyone.\n\nParkGrid Team");

        mailSender.send(message);
    }
    private String mask(String email) {
        int at=email.indexOf('@'); return email.substring(0,Math.min(2,at))+"***"+email.substring(at);
    }
}