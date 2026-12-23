package com.noqs.hireflow.auth.controller;

import com.noqs.hireflow.auth.dto.AuthDtos.AuthResponse;
import com.noqs.hireflow.auth.dto.AuthDtos.ForgotPasswordRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.LoginRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.RegisterRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.RegisterResponse;
import com.noqs.hireflow.auth.dto.AuthDtos.SetPasswordRequest;
import com.noqs.hireflow.auth.dto.AuthDtos.Session;
import com.noqs.hireflow.auth.dto.AuthDtos.TokenRequest;
import com.noqs.hireflow.auth.service.AuthService;
import com.noqs.hireflow.security.CurrentUser;
import com.noqs.hireflow.user.dto.UserDtos.MeResponse;
import com.noqs.hireflow.user.dto.UserDtos.UpdateMeRequest;
import com.noqs.hireflow.user.service.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String COOKIE = "refresh_token";
    private static final String COOKIE_PATH = "/api/auth";

    private final AuthService auth;
    private final UserService userService;
    private final CurrentUser currentUser;
    private final boolean cookieSecure;

    public AuthController(AuthService auth, UserService userService, CurrentUser currentUser,
                          @Value("${app.auth.cookie-secure}") boolean cookieSecure) {
        this.auth = auth;
        this.userService = userService;
        this.currentUser = currentUser;
        this.cookieSecure = cookieSecure;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmail(@Valid @RequestBody TokenRequest request) {
        auth.verifyEmail(request.token());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        return withCookie(auth.login(request), response);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@CookieValue(name = COOKIE, required = false) String refreshToken,
                                HttpServletResponse response) {
        return withCookie(auth.refresh(refreshToken), response);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = COOKIE, required = false) String refreshToken,
                       HttpServletResponse response) {
        auth.logout(refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", 0).toString());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        auth.forgotPassword(request.email());
    }

    @PostMapping("/set-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setPassword(@Valid @RequestBody SetPasswordRequest request) {
        auth.setPassword(request.token(), request.password());
    }

    @GetMapping("/me")
    public MeResponse me() {
        return userService.me(currentUser.id());
    }

    @PatchMapping("/me")
    public MeResponse updateMe(@Valid @RequestBody UpdateMeRequest request) {
        return userService.updateMe(currentUser.id(), request);
    }

    private AuthResponse withCookie(Session session, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookie(session.refreshToken(), auth.refreshTtl().toSeconds()).toString());
        return session.response();
    }

    private ResponseCookie cookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAgeSeconds)
                .build();
    }
}