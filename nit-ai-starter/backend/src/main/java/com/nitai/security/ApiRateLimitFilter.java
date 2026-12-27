package com.nitai.security;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.nitai.error.ApiProblemFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Sliding-window per-IP, per-tier rate limiter for API endpoints.
 */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_SECONDS = 60L;

    private final boolean enabled;
    private final int authLimitPerMinute;
    private final int aiLimitPerMinute;
    private final int outboundLimitPerMinute;
    private final int generalLimitPerMinute;
    private final ApiProblemFactory problemFactory;
    private final ObjectMapper objectMapper;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public ApiRateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.auth-per-minute:10}") int authLimitPerMinute,
            @Value("${app.rate-limit.ai-per-minute:30}") int aiLimitPerMinute,
            @Value("${app.rate-limit.outbound-per-minute:15}") int outboundLimitPerMinute,
            @Value("${app.rate-limit.general-per-minute:120}") int generalLimitPerMinute,
            ApiProblemFactory problemFactory,
            ObjectMapper objectMapper) {
        this.enabled = enabled;
        this.authLimitPerMinute = Math.max(1, authLimitPerMinute);
        this.aiLimitPerMinute = Math.max(1, aiLimitPerMinute);
        this.outboundLimitPerMinute = Math.max(1, outboundLimitPerMinute);
        this.generalLimitPerMinute = Math.max(1, generalLimitPerMinute);
        this.problemFactory = problemFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String path = request.getRequestURI();
        return HttpMethod.OPTIONS.matches(request.getMethod())
                || path == null
                || !path.startsWith("/api/v1/")
                || "/api/v1/health".equals(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        RateTier tier = resolveTier(request.getRequestURI());
        int limit = limitForTier(tier);
        String clientIp = resolveClientIp(request);
        long currentEpochMinute = Instant.now().getEpochSecond() / WINDOW_SECONDS;
        String key = tier.name() + "|" + clientIp;

        if (counters.size() > 5_000) {
            counters.entrySet().removeIf(entry -> entry.getValue().epochMinute < currentEpochMinute - 1);
        }

        WindowCounter counter = counters.compute(key, (ignored, existing) -> {
            if (existing == null || existing.epochMinute != currentEpochMinute) {
                return new WindowCounter(currentEpochMinute);
            }
            return existing;
        });

        int count = counter.count.incrementAndGet();
        int remaining = Math.max(0, limit - count);
        response.setHeader("X-RateLimit-Limit", String.valueOf(limit));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(remaining));

        if (count > limit) {
            long secondsUntilReset = WINDOW_SECONDS - (Instant.now().getEpochSecond() % WINDOW_SECONDS);
            response.setHeader("Retry-After", String.valueOf(Math.max(1L, secondsUntilReset)));
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            ProblemDetail problem = problemFactory.create(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "RATE_LIMIT_EXCEEDED",
                    "Too many requests. Wait before retrying.",
                    request,
                    response);
            objectMapper.writeValue(response.getOutputStream(), problem);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private RateTier resolveTier(String path) {
        if (path.startsWith("/api/v1/auth/local/login") || path.startsWith("/api/v1/auth/local/register")) {
            return RateTier.AUTH;
        }
        if (path.startsWith("/api/v1/ai/chat") || path.startsWith("/api/v1/ai/image")
                || (path.startsWith("/api/v1/messages/") && path.endsWith("/draft"))) {
            return RateTier.AI;
        }
        if (path.startsWith("/api/v1/messages/") && (path.endsWith("/whatsapp") || path.endsWith("/call"))) {
            return RateTier.OUTBOUND;
        }
        return RateTier.GENERAL;
    }

    private int limitForTier(RateTier tier) {
        return switch (tier) {
            case AUTH -> authLimitPerMinute;
            case AI -> aiLimitPerMinute;
            case OUTBOUND -> outboundLimitPerMinute;
            case GENERAL -> generalLimitPerMinute;
        };
    }

    private String resolveClientIp(HttpServletRequest request) {
        String cfIp = request.getHeader("CF-Connecting-IP");
        if (cfIp != null && !cfIp.isBlank()) {
            return cfIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private enum RateTier {
        AUTH, AI, OUTBOUND, GENERAL
    }

    private static final class WindowCounter {
        private final long epochMinute;
        private final AtomicInteger count = new AtomicInteger(0);

        private WindowCounter(long epochMinute) {
            this.epochMinute = epochMinute;
        }
    }
}
