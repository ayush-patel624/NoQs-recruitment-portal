package com.noqs.hireflow.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

/** matchScore and assignedInterviewer are only filled for HR and are omitted otherwise. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApplicationResponse(
        UUID id, JobRef job, CandidateRef candidate, String phone, String linkedinUrl,
        String portfolioUrl, String additionalInfo, String resumeFileName, String status,
        int version, Instant createdAt, Integer matchScore, InterviewerRef assignedInterviewer) {

    public record JobRef(UUID id, String title) {
    }

    public record CandidateRef(UUID id, String name, String email) {
    }

    public record InterviewerRef(UUID id, String name, int roundNo) {
    }
}