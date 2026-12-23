package com.noqs.hireflow.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 200) String password) {}

    public record RegisterResponse(UUID id, String email) {}

    public record LoginRequest(
            @NotBlank @Size(max = 254) String email,
            @NotBlank @Size(max = 200) String password) {}

    public record TokenRequest(@NotBlank @Size(max = 200) String token) {}

    public record ForgotPasswordRequest(@NotBlank @Size(max = 254) String email) {}

    public record SetPasswordRequest(
            @NotBlank @Size(max = 200) String token,
            @NotBlank @Size(max = 200) String password) {}

    public record UserSummary(UUID id, String name, String role) {}

    public record AuthResponse(String accessToken, long expiresIn, UserSummary user) {}

    /** The refresh token travels only in the HttpOnly cookie, never in the body. */
    public record Session(AuthResponse response, String refreshToken) {}
}