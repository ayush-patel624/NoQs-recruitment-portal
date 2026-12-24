package com.noqs.hireflow.ai;

import java.util.regex.Pattern;

/** Removes direct identifiers before resume text is sent to the AI (SRS privacy requirement). */
public final class ResumeRedactor {

    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern URL = Pattern.compile(
            "(?i)\\b(https?://|www\\.|linkedin\\.com/|github\\.com/)\\S+");
    // Ten or more digits, so that year ranges such as 2022 - 2026 are kept.
    private static final Pattern PHONE = Pattern.compile("(?<!\\w)\\+?\\(?\\d(?:[ ()-]{0,2}\\d){9,13}(?!\\w)");

    private ResumeRedactor() {
    }

    public static String redact(String text, String candidateName) {
        String out = EMAIL.matcher(text).replaceAll("[email]");
        out = URL.matcher(out).replaceAll("[link]");
        out = PHONE.matcher(out).replaceAll("[phone]");
        if (candidateName != null && !candidateName.isBlank()) {
            out = Pattern.compile(Pattern.quote(candidateName.trim()),
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(out).replaceAll("[candidate]");
        }
        return out;
    }
}