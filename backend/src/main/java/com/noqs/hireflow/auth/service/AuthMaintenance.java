package com.noqs.hireflow.auth.service;

import com.noqs.hireflow.user.repository.AccountTokenRepository;
import com.noqs.hireflow.user.repository.RefreshTokenRepository;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Nightly clean-up of expired tokens. */
@Component
public class AuthMaintenance {

    private static final Logger log = LoggerFactory.getLogger(AuthMaintenance.class);

    private final RefreshTokenRepository refreshTokens;
    private final AccountTokenRepository accountTokens;

    public AuthMaintenance(RefreshTokenRepository refreshTokens, AccountTokenRepository accountTokens) {
        this.refreshTokens = refreshTokens;
        this.accountTokens = accountTokens;
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purge() {
        Instant now = Instant.now();
        int a = refreshTokens.deleteExpired(now);
        int b = accountTokens.deleteExpired(now.minus(Duration.ofDays(7)));
        log.info("Purged {} refresh tokens and {} account tokens", a, b);
    }
}