package com.noqs.hireflow.application;

import java.util.Map;
import java.util.Set;

/**
 * Manual status changes allowed to HR. INTERVIEW_SCHEDULED and INTERVIEW_COMPLETED are set by the
 * interview module, so HR cannot set them by hand.
 */
final class ApplicationStatusRules {

    private static final Map<String, Set<String>> HR_TRANSITIONS = Map.of(
            "APPLIED", Set.of("UNDER_REVIEW", "SHORTLISTED", "REJECTED"),
            "UNDER_REVIEW", Set.of("SHORTLISTED", "REJECTED"),
            "SHORTLISTED", Set.of("UNDER_REVIEW", "REJECTED"),
            "INTERVIEW_COMPLETED", Set.of("SHORTLISTED", "SELECTED", "REJECTED"),
            "REJECTED", Set.of("UNDER_REVIEW"));

    private static final Set<String> WITHDRAWABLE =
            Set.of("APPLIED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW_COMPLETED");

    private ApplicationStatusRules() {
    }

    static boolean hrCanMove(String from, String to) {
        return HR_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** A scheduled interview must be cancelled first so its slot is released. */
    static boolean canWithdraw(String status) {
        return WITHDRAWABLE.contains(status);
    }
}