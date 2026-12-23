package com.noqs.hireflow.auth.service;

import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.common.util.TokenUtil;
import com.noqs.hireflow.user.entity.AccountToken;
import com.noqs.hireflow.user.entity.TokenType;
import com.noqs.hireflow.user.entity.User;
import com.noqs.hireflow.user.repository.AccountTokenRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** One-time tokens for email verification, interviewer invites and password resets. Only the SHA-256 hash is stored. */
@Service
public class AccountTokenService {

    private final AccountTokenRepository tokens;

    public AccountTokenService(AccountTokenRepository tokens) {
        this.tokens = tokens;
    }

    /** Returns the raw token, which exists only in the email link. */
    @Transactional
    public String issue(User user, TokenType type, Duration ttl) {
        String raw = TokenUtil.randomToken();
        tokens.save(new AccountToken(user, type, TokenUtil.sha256(raw), Instant.now().plus(ttl)));
        return raw;
    }

    /** Validates and burns the token. Call inside a transaction so a later failure restores it. */
    @Transactional
    public AccountToken consume(String raw, TokenType... allowed) {
        if (raw == null || raw.isBlank()) throw invalid();
        AccountToken token = tokens.findByTokenHash(TokenUtil.sha256(raw.trim())).orElseThrow(AccountTokenService::invalid);
        Instant now = Instant.now();
        if (!List.of(allowed).contains(token.getType()) || token.getUsedAt() != null || token.getExpiresAt().isBefore(now)) {
            throw invalid();
        }
        if (tokens.markUsed(token.getId(), now) == 0) throw invalid();
        return token;
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "TOKEN_INVALID", "This link is invalid or has expired");
    }
}