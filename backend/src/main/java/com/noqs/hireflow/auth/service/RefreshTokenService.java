package com.noqs.hireflow.auth.service;

import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.common.util.TokenUtil;
import com.noqs.hireflow.user.entity.RefreshToken;
import com.noqs.hireflow.user.entity.User;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.repository.RefreshTokenRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opaque, rotating refresh tokens. A rotated token that is presented again after the grace period
 * means it was stolen or replayed, so every session of that user is ended.
 */
@Service
public class RefreshTokenService {

    /** Two near-simultaneous refresh calls from one browser must not log the user out. */
    private static final Duration GRACE = Duration.ofSeconds(10);

    public record Rotation(User user, String newToken) {}

    private final RefreshTokenRepository tokens;
    private final Duration ttl;

    public RefreshTokenService(RefreshTokenRepository tokens, @Value("${app.auth.refresh-ttl-days}") long days) {
        this.tokens = tokens;
        this.ttl = Duration.ofDays(days);
    }

    public Duration ttl() { return ttl; }

    @Transactional
    public String issue(User user) {
        String raw = TokenUtil.randomToken();
        tokens.save(new RefreshToken(user, TokenUtil.sha256(raw), Instant.now().plus(ttl)));
        return raw;
    }

    /** noRollbackFor keeps the "end all sessions" delete when we then answer 401. */
    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String raw) {
        if (raw == null || raw.isBlank()) throw unauthenticated();
        RefreshToken token = tokens.findByTokenHash(TokenUtil.sha256(raw.trim())).orElseThrow(RefreshTokenService::unauthenticated);
        Instant now = Instant.now();
        User user = token.getUser();
        if (token.getRevokedAt() != null) {
            if (token.getRevokedAt().isBefore(now.minus(GRACE))) {
                tokens.deleteAllForUser(user.getId());
            }
            throw unauthenticated();
        }
        if (token.getExpiresAt().isBefore(now) || user.getStatus() != UserStatus.ACTIVE) {
            throw unauthenticated();
        }
        if (tokens.revokeIfActive(token.getId(), now) == 0) throw unauthenticated();
        return new Rotation(user, issue(user));
    }

    /** Logout: the row is deleted, so replaying the old cookie is a plain 401. */
    @Transactional
    public void revoke(String raw) {
        if (raw != null && !raw.isBlank()) tokens.deleteByHash(TokenUtil.sha256(raw.trim()));
    }

    @Transactional
    public void revokeAll(UUID userId) {
        tokens.deleteAllForUser(userId);
    }

    private static ApiException unauthenticated() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please sign in again");
    }
}