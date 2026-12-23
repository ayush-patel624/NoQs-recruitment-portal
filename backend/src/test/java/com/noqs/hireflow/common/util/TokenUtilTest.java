package com.noqs.hireflow.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class TokenUtilTest {

    @Test
    void sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", TokenUtil.sha256("abc"));
    }

    @Test
    void randomTokensDiffer() {
        assertNotEquals(TokenUtil.randomToken(), TokenUtil.randomToken());
    }

    @Test
    void emailsAreLowercasedAndTrimmed() {
        assertEquals("a@b.com", Emails.normalise("  A@B.com "));
    }
}