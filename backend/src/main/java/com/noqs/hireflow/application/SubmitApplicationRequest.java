package com.noqs.hireflow.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SubmitApplicationRequest(
        @NotNull UUID jobId,
        @NotBlank @Pattern(regexp = "[+0-9 ()-]{7,20}", message = "must be a valid phone number") String phone,
        @Size(max = 300) String linkedinUrl,
        @Size(max = 300) String portfolioUrl,
        @Size(max = 2000) String additionalInfo) {
}