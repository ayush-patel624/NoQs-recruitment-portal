package com.noqs.hireflow.job;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record JobResponse(
        UUID id, String title, String description, String department, List<String> requiredSkills,
        String experience, String education, String type, int openings, LocalDate deadline, String status) {
}