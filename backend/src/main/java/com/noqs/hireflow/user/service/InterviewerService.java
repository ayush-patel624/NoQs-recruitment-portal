package com.noqs.hireflow.user.service;

import com.noqs.hireflow.auth.service.AccountTokenService;
import com.noqs.hireflow.auth.service.MailService;
import com.noqs.hireflow.auth.service.RefreshTokenService;
import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.common.response.PageResponse;
import com.noqs.hireflow.common.util.Emails;
import com.noqs.hireflow.common.util.Paging;
import com.noqs.hireflow.user.dto.UserDtos.InterviewerDto;
import com.noqs.hireflow.user.dto.UserDtos.InviteInterviewerRequest;
import com.noqs.hireflow.user.dto.UserDtos.UpdateInterviewerRequest;
import com.noqs.hireflow.user.entity.InterviewerProfile;
import com.noqs.hireflow.user.entity.Role;
import com.noqs.hireflow.user.entity.TokenType;
import com.noqs.hireflow.user.entity.User;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.repository.InterviewerProfileRepository;
import com.noqs.hireflow.user.repository.UserRepository;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** HR-side management of interviewer accounts. */
@Service("interviewerAccountService")
public class InterviewerService {

    private static final Duration INVITE_TTL = Duration.ofHours(72);

    private final UserRepository users;
    private final UserService userService;
    private final InterviewerProfileRepository profiles;
    private final AccountTokenService accountTokens;
    private final RefreshTokenService refreshTokens;
    private final MailService mail;
    private final String frontendUrl;

    public InterviewerService(UserRepository users, UserService userService, InterviewerProfileRepository profiles,
                              AccountTokenService accountTokens, RefreshTokenService refreshTokens, MailService mail,
                              @Value("${app.frontend-url}") String frontendUrl) {
        this.users = users;
        this.userService = userService;
        this.profiles = profiles;
        this.accountTokens = accountTokens;
        this.refreshTokens = refreshTokens;
        this.mail = mail;
        this.frontendUrl = frontendUrl;
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewerDto> list(int page, int size, UserStatus status) {
        var pageable = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<InterviewerProfile> result = status == null
                ? profiles.findAll(pageable)
                : profiles.findByUserStatus(status, pageable);
        return PageResponse.of(result.map(InterviewerDto::from));
    }

    @Transactional
    public InterviewerDto invite(InviteInterviewerRequest r) {
        String email = Emails.normalise(r.email());
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email is already registered");
        }
        User user;
        try {
            user = userService.create(r.name(), email, null, Role.INTERVIEWER, UserStatus.PENDING);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email is already registered");
        }
        InterviewerProfile profile = profiles.findByUserId(user.getId()).orElseThrow();
        profile.setDesignation(UserService.blankToNull(r.designation()));
        if (r.expertise() != null) profile.setExpertise(UserService.cleanList(r.expertise()));
        sendInvite(user);
        return InterviewerDto.from(profile);
    }

    /** Issues a fresh invite link for an interviewer who has not set a password yet. */
    @Transactional
    public void resendInvite(UUID profileId) {
        InterviewerProfile p = profiles.findWithUserById(profileId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Interviewer not found"));
        if (p.getUser().getPasswordHash() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "POLICY_VIOLATION", "Interviewer has already accepted the invite");
        }
        sendInvite(p.getUser());
    }

    @Transactional
    public InterviewerDto update(UUID profileId, UpdateInterviewerRequest r) {
        InterviewerProfile p = profiles.findWithUserById(profileId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Interviewer not found"));
        if (r.designation() != null) p.setDesignation(UserService.blankToNull(r.designation()));
        if (r.expertise() != null) p.setExpertise(UserService.cleanList(r.expertise()));
        if (r.status() != null) {
            User user = p.getUser();
            switch (r.status()) {
                case ACTIVE -> {
                    if (user.getPasswordHash() == null) {
                        throw new ApiException(HttpStatus.CONFLICT, "POLICY_VIOLATION", "Interviewer has not accepted the invite yet");
                    }
                    user.setStatus(UserStatus.ACTIVE);
                }
                case DISABLED -> {
                    user.setStatus(UserStatus.DISABLED);
                    refreshTokens.revokeAll(user.getId());
                }
                case PENDING -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Status must be ACTIVE or DISABLED");
            }
        }
        return InterviewerDto.from(p);
    }

    private void sendInvite(User user) {
        String token = accountTokens.issue(user, TokenType.INVITE, INVITE_TTL);
        mail.send(user.getEmail(), "You have been invited to NoQs HireFlow",
                "Hello " + user.getName() + ",\n\nHR has created an interviewer account for you.\n"
                        + "Set your password here (valid for 72 hours):\n"
                        + frontendUrl + "/set-password?token=" + token + "\n");
    }
}