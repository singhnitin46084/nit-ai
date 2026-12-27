package com.nitai.error;

import java.net.URI;
import java.util.UUID;

import com.nitai.config.RequestLoggingFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

@Component
public class ApiProblemFactory {

    public ProblemDetail create(
            HttpStatusCode status,
            String code,
            String detail,
            HttpServletRequest request,
            HttpServletResponse response) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        problem.setTitle(HttpStatus.resolve(status.value()) == null
                ? "HTTP error"
                : HttpStatus.valueOf(status.value()).getReasonPhrase());
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("code", code);

        Object requestCorrelationId = request.getAttribute(RequestLoggingFilter.CORRELATION_ATTRIBUTE);
        String correlationId = requestCorrelationId instanceof String value
                ? value
                : UUID.randomUUID().toString();
        response.setHeader(RequestLoggingFilter.CORRELATION_HEADER, correlationId);
        problem.setProperty("correlationId", correlationId);
        return problem;
    }
}
