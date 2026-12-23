package com.noqs.hireflow.security;

import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.user.entity.Role;
import com.noqs.hireflow.user.repository.CandidateProfileRepository;
import com.noqs.hireflow.user.repository.InterviewerProfileRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The caller's identity inside services. Role checks belong on controllers (@PreAuthorize);
 * ownership checks (this application is mine, this interview is assigned to me) belong in services using these ids.
 */
@Component("authCurrentUser")
public class CurrentUser {

    private final CandidateProfileRepository candidates;
    private final InterviewerProfileRepository interviewers;

    public CurrentUser(CandidateProfileRepository candidates, InterviewerProfileRepository interviewers) {
        this.candidates = candidates;
        this.interviewers = interviewers;
    }

    /** users.id of the caller. */
    public UUID id() {
        return UUID.fromString(authentication().getName());
    }

    public Role role() {
        for (GrantedAuthority a : authentication().getAuthorities()) {
            String name = a.getAuthority();
            if (name.startsWith("ROLE_")) {
                return Role.valueOf(name.substring("ROLE_".length()));
            }
        }
        throw forbidden();
    }

    public boolean isAdmin() { return role() == Role.ADMIN; }

    /** candidate_profiles.id, the value stored in applications.candidate_id. */
    public UUID candidateProfileId() {
        return candidates.findByUserId(id()).orElseThrow(CurrentUser::forbidden).getId();
    }

    /** interviewer_profiles.id, the value stored in assignments.interviewer_id and slots.interviewer_id. */
    public UUID interviewerProfileId() {
        return interviewers.findByUserId(id()).orElseThrow(CurrentUser::forbidden).getId();
    }

    private Authentication authentication() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required");
        }
        return a;
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have access to this resource");
    }
}