package com.nitai.config;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.nitai.service.OperationalMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLoggingFilter.class);
    public static final String CORRELATION_HEADER = "X-Correlation-ID";
    public static final String CORRELATION_ATTRIBUTE = "correlationId";

    private final ObjectProvider<OperationalMetricsService> metricsServiceProvider;

    public RequestLoggingFilter(ObjectProvider<OperationalMetricsService> metricsServiceProvider) {
        this.metricsServiceProvider = metricsServiceProvider;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String correlationId = UUID.randomUUID().toString();
        long startedAt = System.nanoTime();
        request.setAttribute(CORRELATION_ATTRIBUTE, correlationId);
        MDC.put(CORRELATION_ATTRIBUTE, correlationId);
        response.setHeader(CORRELATION_HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMillis = (System.nanoTime() - startedAt) / 1_000_000;
            OperationalMetricsService metricsService = metricsServiceProvider.getIfAvailable();
            if (metricsService != null) {
                metricsService.recordHttpRequest(response.getStatus(), durationMillis);
            }
            LOGGER.info("http_request method={} path={} status={} durationMs={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    response.getStatus(),
                    durationMillis);
            MDC.remove(CORRELATION_ATTRIBUTE);
        }
    }
}
