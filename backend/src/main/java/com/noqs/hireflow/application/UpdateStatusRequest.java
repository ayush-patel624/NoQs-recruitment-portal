package com.noqs.hireflow.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotBlank String status, @NotNull Integer version) {
}