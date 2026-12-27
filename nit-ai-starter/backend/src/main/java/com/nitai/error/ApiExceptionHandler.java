package com.nitai.error;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final ApiProblemFactory problemFactory;

    public ApiExceptionHandler(ApiProblemFactory problemFactory) {
        this.problemFactory = problemFactory;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        ProblemDetail problem = problemFactory.create(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR",
                "One or more request fields are invalid.",
                request,
                response);
        List<Map<String, String>> invalidParams = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "name", error.getField(),
                        "reason", error.getDefaultMessage() == null ? "Invalid value." : error.getDefaultMessage()))
                .toList();
        problem.setProperty("invalidParams", invalidParams);
        return response(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MissingServletRequestParameterException.class,
        MissingRequestHeaderException.class,
        MethodArgumentTypeMismatchException.class,
        ConstraintViolationException.class,
        BindException.class
    })
    public ResponseEntity<ProblemDetail> handleInvalidRequest(
            Exception exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        return problem(
                HttpStatus.BAD_REQUEST,
                "INVALID_REQUEST",
                "The request is malformed or contains invalid values.",
                request,
                response);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        return problem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "UNSUPPORTED_MEDIA_TYPE",
                "The request content type is not supported.",
                request,
                response);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ProblemDetail> handleNotAcceptable(
            HttpMediaTypeNotAcceptableException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        return problem(
                HttpStatus.NOT_ACCEPTABLE,
                "NOT_ACCEPTABLE",
                "The requested response format is not available.",
                request,
                response);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleMissingResource(
            NoResourceFoundException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        return problem(
                HttpStatus.NOT_FOUND,
                "RESOURCE_NOT_FOUND",
                "The requested resource was not found.",
                request,
                response);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        return problem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "METHOD_NOT_ALLOWED",
                "The HTTP method is not supported for this resource.",
                request,
                response);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleStatusException(
            ResponseStatusException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
            if (status == HttpStatus.BAD_GATEWAY) {
            return problem(
                    HttpStatus.BAD_GATEWAY,
                    "UPSTREAM_FAILURE",
                    "A required service could not complete the request.",
                    request,
                    response);
        }
            if (status == HttpStatus.SERVICE_UNAVAILABLE) {
                return problem(
                        status,
                        "SERVICE_UNAVAILABLE",
                        "A required service is temporarily unavailable.",
                        request,
                        response);
            }
            if (status == null || status.is5xxServerError()) {
                return problem(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "INTERNAL_ERROR",
                        "An unexpected error occurred. Provide the correlation ID when requesting support.",
                        request,
                        response);
            }
        return switch (status) {
            case BAD_REQUEST -> problem(
                    status, "INVALID_REQUEST", "The request is invalid.", request, response);
            case NOT_FOUND -> problem(
                    status, "RESOURCE_NOT_FOUND", "The requested resource was not found.", request, response);
            case CONFLICT -> problem(
                    status, "STATE_CONFLICT", "The request conflicts with the current resource state.", request, response);
            default -> problem(
                    status, "REQUEST_FAILED", "The request could not be completed.", request, response);
        };
    }

    @ExceptionHandler(OutboundActionException.class)
    public ResponseEntity<ProblemDetail> handleOutboundAction(
            OutboundActionException exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        HttpStatusCode status = exception.getStatusCode();
        ProblemDetail problem = problemFactory.create(
                status, exception.getProblemCode(), exception.getReason(), request, response);
        problem.setProperty("actionId", exception.getActionId());
        problem.setProperty("actionState", exception.getActionState());
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
            Exception exception,
            HttpServletRequest request,
            HttpServletResponse response) {
        LOGGER.error("api_unexpected_error exceptionType={}", exception.getClass().getSimpleName());
        return problem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "An unexpected error occurred. Provide the correlation ID when requesting support.",
                request,
                response);
    }

    private ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String code,
            String detail,
            HttpServletRequest request,
            HttpServletResponse response) {
        return response(status, problemFactory.create(status, code, detail, request, response));
    }

    private ResponseEntity<ProblemDetail> response(HttpStatus status, ProblemDetail problem) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
