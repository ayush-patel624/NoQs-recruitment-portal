package com.noqs.hireflow.security;

import com.noqs.hireflow.common.util.ProblemJson;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Fixed one-minute window per client address for the endpoints that guess or spam: login, register, forgot-password. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LIMITED =
            Set.of("/api/auth/login", "/api/auth/register", "/api/auth/forgot-password");

    private record Window(long minute, int count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxPerMinute;

    public RateLimitFilter(@Value("${app.rate-limit.per-minute}") int maxPerMinute) {
        this.maxPerMinute = maxPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !LIMITED.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long minute = System.currentTimeMillis() / 60_000;
        String key = clientAddress(request) + "|" + request.getRequestURI();
        int count = windows.compute(key,
                (k, w) -> w == null || w.minute() != minute ? new Window(minute, 1) : new Window(minute, w.count() + 1)).count();
        if (windows.size() > 10_000) {
            windows.values().removeIf(w -> w.minute() < minute);
        }
        if (count > maxPerMinute) {
            response.setHeader("Retry-After", "60");
            ProblemJson.write(response, 429, "RATE_LIMITED", "Too many attempts, try again in a minute");
            return;
        }
        chain.doFilter(request, response);
    }

    /** nginx sets X-Forwarded-For to the real client address; the backend port is bound to localhost only. */
    private static String clientAddress(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}