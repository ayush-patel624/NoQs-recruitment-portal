package com.noqs.hireflow.config;

import com.noqs.hireflow.auth.service.PasswordPolicy;
import com.noqs.hireflow.common.util.Emails;
import com.noqs.hireflow.user.entity.Role;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.repository.UserRepository;
import com.noqs.hireflow.user.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first HR account (SEED_ADMIN_EMAIL / SEED_ADMIN_PASSWORD) and, only if SEED_DEMO_USERS=true,
 * three demo accounts that share SEED_DEMO_PASSWORD. Existing emails are never touched.
 */
@Component
public class AccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AccountSeeder.class);

    private final UserRepository users;
    private final UserService userService;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean demoUsers;
    private final String demoPassword;

    public AccountSeeder(UserRepository users, UserService userService, PasswordEncoder encoder, PasswordPolicy policy,
                         @Value("${app.seed.admin-email}") String adminEmail,
                         @Value("${app.seed.admin-password}") String adminPassword,
                         @Value("${app.seed.demo-users}") boolean demoUsers,
                         @Value("${app.seed.demo-password}") String demoPassword) {
        this.users = users;
        this.userService = userService;
        this.encoder = encoder;
        this.policy = policy;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demoUsers = demoUsers;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!adminEmail.isBlank()) {
            create("HR Admin", adminEmail, adminPassword, Role.ADMIN);
        }
        if (demoUsers) {
            create("Demo HR", "hr@noqs.test", demoPassword, Role.ADMIN);
            create("Demo Interviewer", "interviewer@noqs.test", demoPassword, Role.INTERVIEWER);
            create("Demo Candidate", "candidate@noqs.test", demoPassword, Role.CANDIDATE);
        }
    }

    private void create(String name, String rawEmail, String password, Role role) {
        String email = Emails.normalise(rawEmail);
        if (users.existsByEmail(email)) return;
        policy.check(password);
        userService.create(name, email, encoder.encode(password), role, UserStatus.ACTIVE);
        log.info("Seeded {} account {}", role, email);
    }
}