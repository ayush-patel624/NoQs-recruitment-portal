package com.noqs.hireflow.auth.service;

import com.noqs.hireflow.auth.dto.AuthDtos.AuthResponse;
import com.noqs.hireflow.auth.dto.AuthDtos.LoginRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.RegisterRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.RegisterResponse;
import com.noqs.hireflow.auth.dto.AuthDtos.Session;
import com.noqs.hireflow.auth.dto.AuthDtos.UserSummary;
import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.common.util.Emails;
import com.noqs.hireflow.security.JwtService;
import com.noqs.hireflow.user.entity.AccountToken;
import com.noqs.hireflow.user.entity.Role;
import com.noqs.hireflow.user.entity.TokenType;
import com.noqs.hireflow.user.entity.User;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.repository.UserRepository;
import com.noqs.hireflow.user.service.UserService;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Duration VERIFY_TTL = Duration.ofHours(24);
    private static final Duration RESET_TTL = Duration.ofHours(1);

    private final UserRepository users;
    private final UserService userService;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final JwtService jwt;
    private final RefreshTokenService refreshTokens;
    private final AccountTokenService accountTokens;
    private final MailService mail;
    private final boolean requireVerification;
    private final String frontendUrl;
    /** Compared against when the email is unknown, so response time does not reveal which emails exist. */
    private final String dummyHash;

    public AuthService(UserRepository users, UserService userService, PasswordEncoder encoder, PasswordPolicy policy,
                       JwtService jwt, RefreshTokenService refreshTokens, AccountTokenService accountTokens,
                       MailService mail,
                       @Value("${app.auth.require-email-verification}") boolean requireVerification,
                       @Value("${app.frontend-url}") String frontendUrl) {
        this.users = users;
        this.userService = userService;
        this.encoder = encoder;
        this.policy = policy;
        this.jwt = jwt;
        this.refreshTokens = refreshTokens;
        this.accountTokens = accountTokens;
        this.mail = mail;
        this.requireVerification = requireVerification;
        this.frontendUrl = frontendUrl;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    public java.time.Duration refreshTtl() { return refreshTokens.ttl(); }

    @Transactional
    public RegisterResponse register(RegisterRequest r) {
        String email = Emails.normalise(r.email());
        policy.check(r.password());
        if (users.existsByEmail(email)) throw emailTaken();
        User user;
        try {
            user = userService.create(r.name(), email, encoder.encode(r.password()), Role.CANDIDATE,
                    requireVerification ? UserStatus.PENDING : UserStatus.ACTIVE);
        } catch (DataIntegrityViolationException e) {
            throw emailTaken();
        }
        if (requireVerification) {
            String token = accountTokens.issue(user, TokenType.VERIFY, VERIFY_TTL);
            mail.send(email, "Verify your NoQs HireFlow account",
                    "Hello " + user.getName() + ",\n\nConfirm your email address (valid for 24 hours):\n"
                            + frontendUrl + "/verify-email?token=" + token + "\n");
        }
        return new RegisterResponse(user.getId(), user.getEmail());
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        AccountToken token = accountTokens.consume(rawToken, TokenType.VERIFY);
        User user = token.getUser();
        if (user.getStatus() == UserStatus.PENDING) user.setStatus(UserStatus.ACTIVE);
    }

    public Session login(LoginRequest r) {
        User user = users.findByEmail(Emails.normalise(r.email())).orElse(null);
        String hash = user != null && user.getPasswordHash() != null ? user.getPasswordHash() : dummyHash;
        boolean matches = encoder.matches(r.password(), hash);
        if (user == null || user.getPasswordHash() == null || !matches) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Incorrect email or password");
        }
        if (user.getStatus() == UserStatus.PENDING) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED", "Verify your email before signing in");
        }
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "This account is disabled");
        }
        return session(user, refreshTokens.issue(user));
    }

    public Session refresh(String rawRefreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(rawRefreshToken);
        return session(rotation.user(), rotation.newToken());
    }

    public void logout(String rawRefreshToken) {
        refreshTokens.revoke(rawRefreshToken);
    }

    /** Always succeeds from the caller's point of view, so it cannot be used to find registered emails. */
    @Transactional
    public void forgotPassword(String email) {
        users.findByEmail(Emails.normalise(email))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(u -> {
                    String token = accountTokens.issue(u, TokenType.RESET, RESET_TTL);
                    mail.send(u.getEmail(), "Reset your NoQs HireFlow password",
                            "Hello " + u.getName() + ",\n\nReset your password here (valid for 1 hour):\n"
                                    + frontendUrl + "/set-password?token=" + token
                                    + "\n\nIf you did not ask for this, ignore this email.\n");
                });
    }

    /** Completes an interviewer invite or a password reset. */
    @Transactional
    public void setPassword(String rawToken, String newPassword) {
        policy.check(newPassword);
        AccountToken token = accountTokens.consume(rawToken, TokenType.INVITE, TokenType.RESET);
        User user = token.getUser();
        user.setPasswordHash(encoder.encode(newPassword));
        if (user.getStatus() == UserStatus.PENDING) user.setStatus(UserStatus.ACTIVE);
        refreshTokens.revokeAll(user.getId());
    }

    private Session session(User user, String refreshToken) {
        AuthResponse body = new AuthResponse(jwt.issue(user), jwt.ttlSeconds(),
                new UserSummary(user.getId(), user.getName(), user.getRole().name()));
        return new Session(body, refreshToken);
    }

    private static ApiException emailTaken() {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email is already registered");
    }
}