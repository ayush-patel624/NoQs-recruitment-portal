package com.noqs.hireflow.common.exception;

import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Every error uses the shape {status, code, title, errors}. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ProblemDetail handle(ApiException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(e.status(), e.getMessage());
        p.setTitle(e.getMessage());
        p.setProperty("code", e.code());
        return p;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(err -> Map.of(
                        "field", err.getField(),
                        "message", err.getDefaultMessage() == null ? "invalid value" : err.getDefaultMessage()))
                .toList();
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request");
        p.setTitle("Invalid request");
        p.setProperty("code", "VALIDATION_FAILED");
        p.setProperty("errors", errors);
        return p;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadable(HttpMessageNotReadableException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Malformed request body");
        p.setTitle("Invalid request");
        p.setProperty("code", "VALIDATION_FAILED");
        return p;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Invalid value for parameter '" + e.getName() + "'");
        p.setTitle("Invalid request");
        p.setProperty("code", "VALIDATION_FAILED");
        return p;
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail handleAccessDenied(AccessDeniedException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Access denied");
        p.setTitle("Forbidden");
        p.setProperty("code", "FORBIDDEN");
        return p;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleDataIntegrity(DataIntegrityViolationException e) {
        String message = e.getMostSpecificCause() != null ? e.getMostSpecificCause().getMessage() : "";
        String code = "POLICY_VIOLATION";
        String detail = "Request conflicts with existing data";
        if (message.contains("slots_no_overlap")) {
            code = "SLOT_OVERLAP";
            detail = "Slot overlaps with an existing slot";
        } else if (message.contains("one_booking_per_slot")) {
            code = "SLOT_UNAVAILABLE";
            detail = "Slot is already booked";
        } else if (message.contains("one_booking_per_round")) {
            code = "INVALID_TRANSITION";
            detail = "This application round already has a scheduled interview";
        } else if (message.contains("feedback_interview_id_key")) {
            code = "ALREADY_SUBMITTED";
            detail = "Feedback has already been submitted for this interview";
        }
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail);
        p.setTitle(detail);
        p.setProperty("code", code);
        return p;
    }
}
