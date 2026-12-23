package com.noqs.hireflow.auth.service;

import com.noqs.hireflow.common.exception.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** At least 10 characters. BCrypt only reads the first 72 bytes, so longer passwords are rejected. */
@Component
public class PasswordPolicy {

    public void check(String password) {
        if (password == null || password.length() < 10) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Password must be at least 10 characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Password must be at most 72 bytes");
        }
    }
}