package com.noqs.hireflow.user.service;

import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.user.dto.UserDtos.CandidateProfileDto;
import com.noqs.hireflow.user.dto.UserDtos.InterviewerProfileDto;
import com.noqs.hireflow.user.dto.UserDtos.MeResponse;
import com.noqs.hireflow.user.dto.UserDtos.UpdateMeRequest;
import com.noqs.hireflow.user.entity.CandidateProfile;
import com.noqs.hireflow.user.entity.InterviewerProfile;
import com.noqs.hireflow.user.entity.Role;
import com.noqs.hireflow.user.entity.User;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.repository.CandidateProfileRepository;
import com.noqs.hireflow.user.repository.InterviewerProfileRepository;
import com.noqs.hireflow.user.repository.UserRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;
    private final CandidateProfileRepository candidates;
    private final InterviewerProfileRepository interviewers;

    public UserService(UserRepository users, CandidateProfileRepository candidates,
                       InterviewerProfileRepository interviewers) {
        this.users = users;
        this.candidates = candidates;
        this.interviewers = interviewers;
    }

    /** Creates the user and the profile row that matches its role. The email must already be normalised. */
    @Transactional
    public User create(String name, String email, String passwordHash, Role role, UserStatus status) {
        User user = users.saveAndFlush(new User(name.trim(), email, passwordHash, role, status));
        if (role == Role.CANDIDATE) {
            candidates.save(new CandidateProfile(user));
        } else if (role == Role.INTERVIEWER) {
            interviewers.save(new InterviewerProfile(user));
        }
        return user;
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Account not found"));
        return MeResponse.of(user, profileOf(user));
    }

    @Transactional
    public MeResponse updateMe(UUID userId, UpdateMeRequest r) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Account not found"));
        if (r.name() != null) {
            if (r.name().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Name must not be blank");
            }
            user.setName(r.name().trim());
        }
        if (user.getRole() == Role.CANDIDATE) {
            CandidateProfile p = candidates.findByUserId(userId).orElseGet(() -> candidates.save(new CandidateProfile(user)));
            if (r.phone() != null) p.setPhone(blankToNull(r.phone()));
            if (r.linkedinUrl() != null) p.setLinkedinUrl(blankToNull(r.linkedinUrl()));
            if (r.portfolioUrl() != null) p.setPortfolioUrl(blankToNull(r.portfolioUrl()));
        } else if (user.getRole() == Role.INTERVIEWER) {
            InterviewerProfile p = interviewers.findByUserId(userId).orElseGet(() -> interviewers.save(new InterviewerProfile(user)));
            if (r.designation() != null) p.setDesignation(blankToNull(r.designation()));
            if (r.expertise() != null) p.setExpertise(cleanList(r.expertise()));
        }
        return MeResponse.of(user, profileOf(user));
    }

    private Object profileOf(User user) {
        return switch (user.getRole()) {
            case CANDIDATE -> candidates.findByUserId(user.getId()).map(CandidateProfileDto::from).orElse(null);
            case INTERVIEWER -> interviewers.findByUserId(user.getId()).map(InterviewerProfileDto::from).orElse(null);
            case ADMIN -> null;
        };
    }

    public static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Trims, drops blanks and duplicates, keeps order. */
    public static List<String> cleanList(List<String> in) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String s : in) {
            if (s != null && !s.isBlank()) out.add(s.trim());
        }
        return new ArrayList<>(out);
    }
}