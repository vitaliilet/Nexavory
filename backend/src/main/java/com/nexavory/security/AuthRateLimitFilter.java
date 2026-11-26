package com.nexavory.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

final class AuthRateLimitFilter extends OncePerRequestFilter {
    private final AuthRateLimiter limiter = new AuthRateLimiter(10_000,
            TimeUnit.MINUTES.toNanos(1), System::nanoTime);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getServletPath();
        int limit = switch (path) {
            case "/api/auth/login" -> 10;
            case "/api/auth/register" -> 5;
            case "/api/auth/refresh" -> 30;
            default -> 0;
        };
        if (limit > 0 && "POST".equals(request.getMethod()) &&
                !limiter.allow(request.getRemoteAddr() + "|" + path, limit)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setHeader("Cache-Control", "no-store");
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many authentication requests\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
