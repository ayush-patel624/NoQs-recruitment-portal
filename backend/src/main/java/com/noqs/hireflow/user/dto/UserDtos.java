package com.noqs.hireflow.user.dto;

import com.noqs.hireflow.user.entity.CandidateProfile;
import com.noqs.hireflow.user.entity.InterviewerProfile;
import com.noqs.hireflow.user.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class UserDtos {
    private UserDtos() {}

    public record CandidateProfileDto(String phone, String linkedinUrl, String portfolioUrl) {
        public static CandidateProfileDto from(CandidateProfile p) {
            return new CandidateProfileDto(p.getPhone(), p.getLinkedinUrl(), p.getPortfolioUrl());
        }
    }

    public record InterviewerProfileDto(String designation, List<String> expertise) {
        public static InterviewerProfileDto from(InterviewerProfile p) {
            return new InterviewerProfileDto(p.getDesignation(),
                    p.getExpertise() == null ? List.of() : p.getExpertise());
        }
    }

    /** profile is a CandidateProfileDto, an InterviewerProfileDto, or null for HR. */
    public record MeResponse(UUID id, String name, String email, String role, Object profile) {
        public static MeResponse of(User u, Object profile) {
            return new MeResponse(u.getId(), u.getName(), u.getEmail(), u.getRole().name(), profile);
        }
    }

    /** Every field is optional; null means unchanged and an empty string clears optional text. Fields that do not apply to the caller's role are ignored. */
    public record UpdateMeRequest(
            @Size(max = 100) String name,
            @Pattern(regexp = "^$|^[0-9+()\\- ]{7,20}$", message = "invalid phone number") String phone,
            @Pattern(regexp = "^$|^https?://\\S{1,290}$", message = "must be an http(s) URL") String linkedinUrl,
            @Pattern(regexp = "^$|^https?://\\S{1,290}$", message = "must be an http(s) URL") String portfolioUrl,
            @Size(max = 100) String designation,
            @Size(max = 20) List<@Size(max = 50) String> expertise) {}

    public record InviteInterviewerRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @Size(max = 100) String designation,
            @Size(max = 20) List<@Size(max = 50) String> expertise) {}

    public record UpdateInterviewerRequest(
            @Size(max = 100) String designation,
            @Size(max = 20) List<@Size(max = 50) String> expertise,
            com.noqs.hireflow.user.entity.UserStatus status) {}

    /** id is the interviewer PROFILE id, the one used by assignments and slots. */
    public record InterviewerDto(UUID id, UUID userId, String name, String email,
                                 String designation, List<String> expertise, String status) {
        public static InterviewerDto from(InterviewerProfile p) {
            User u = p.getUser();
            return new InterviewerDto(p.getId(), u.getId(), u.getName(), u.getEmail(), p.getDesignation(),
                    p.getExpertise() == null ? List.of() : p.getExpertise(), u.getStatus().name());
        }
    }
}