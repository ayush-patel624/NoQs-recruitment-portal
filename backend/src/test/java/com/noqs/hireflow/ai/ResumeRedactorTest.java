package com.noqs.hireflow.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResumeRedactorTest {

    @Test
    void removesIdentifiersButKeepsYears() {
        String text = "Asha Rao a.rao@example.com +91 98765 43210 https://github.com/asha B.Tech 2022 - 2026";
        assertEquals("[candidate] [email] [phone] [link] B.Tech 2022 - 2026",
                ResumeRedactor.redact(text, "Asha Rao"));
    }
}