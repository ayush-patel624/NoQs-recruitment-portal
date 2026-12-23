package com.noqs.hireflow.common.util;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Writes the standard error body from servlet filters, where controller advice does not apply. Arguments must be constants. */
public final class ProblemJson {
    private ProblemJson() {}

    public static void write(HttpServletResponse response, int status, String code, String title) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status + ",\"code\":\"" + code
                + "\",\"title\":\"" + title + "\",\"errors\":[]}");
    }
}