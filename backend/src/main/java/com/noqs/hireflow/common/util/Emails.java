package com.noqs.hireflow.common.util;

import java.util.Locale;

public final class Emails {
    private Emails() {}

    public static String normalise(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}