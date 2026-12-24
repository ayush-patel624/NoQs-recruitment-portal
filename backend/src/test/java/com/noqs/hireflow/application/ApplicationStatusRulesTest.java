package com.noqs.hireflow.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ApplicationStatusRulesTest {

    @Test
    void hrCanShortlistButNotSkipToSelected() {
        assertTrue(ApplicationStatusRules.hrCanMove("APPLIED", "SHORTLISTED"));
        assertFalse(ApplicationStatusRules.hrCanMove("APPLIED", "SELECTED"));
        assertFalse(ApplicationStatusRules.hrCanMove("WITHDRAWN", "UNDER_REVIEW"));
        assertFalse(ApplicationStatusRules.hrCanMove("SHORTLISTED", "INTERVIEW_SCHEDULED"));
    }

    @Test
    void cannotWithdrawWithAScheduledInterview() {
        assertTrue(ApplicationStatusRules.canWithdraw("SHORTLISTED"));
        assertFalse(ApplicationStatusRules.canWithdraw("INTERVIEW_SCHEDULED"));
    }
}