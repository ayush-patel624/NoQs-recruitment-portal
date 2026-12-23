package com.noqs.hireflow.auth.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.noqs.hireflow.common.exception.ApiException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsTenCharacters() {
        assertDoesNotThrow(() -> policy.check("abcdefghij"));
    }

    @Test
    void rejectsShortAndNull() {
        assertThrows(ApiException.class, () -> policy.check("short"));
        assertThrows(ApiException.class, () -> policy.check(null));
    }

    @Test
    void rejectsMoreThan72Bytes() {
        assertThrows(ApiException.class, () -> policy.check("a".repeat(73)));
    }
}