package com.noqs.hireflow.job;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;

public record JobRequest(
        @NotBlank String title,
        @NotBlank String description,
        @NotBlank String department,
        @NotNull List<@NotBlank String> requiredSkills,
        String experience,
        String education,
        @NotNull @Pattern(regexp = "INTERNSHIP|FULL_TIME") String type,
        @NotNull @Positive Integer openings,
        @NotNull LocalDate deadline,
        @NotNull @Pattern(regexp = "DRAFT|OPEN|CLOSED") String status) {
}