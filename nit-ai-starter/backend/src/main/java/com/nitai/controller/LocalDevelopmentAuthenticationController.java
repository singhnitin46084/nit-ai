package com.nitai.controller;

import com.nitai.error.ApiProblemFactory;
import com.nitai.security.LocalDevelopmentSessionService;
import com.nitai.security.LocalDevelopmentSessionService.DuplicateLocalAccountException;
import com.nitai.security.LocalDevelopmentSessionService.InvalidLocalPasswordException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/v1/auth/local")
public class LocalDevelopmentAuthenticationController {

    private final LocalDevelopmentSessionService sessions;
    private final ApiProblemFactory problemFactory;

    public LocalDevelopmentAuthenticationController(
            LocalDevelopmentSessionService sessions,
            ApiProblemFactory problemFactory) {
        this.sessions = sessions;
        this.problemFactory = problemFactory;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest credentials,
            HttpServletRequest request,
            HttpServletResponse response) {
        return sessions.authenticate(credentials.username(), credentials.password())
                .<ResponseEntity<?>>map(session -> ResponseEntity.ok(new LoginResponse(
                        session.accessToken(),
                        "Bearer",
                        session.username(),
                        session.displayName(),
                        sessions.expiresInSeconds(session.expiresAt()))))
                .orElseGet(() -> unauthorized(
                        "INVALID_CREDENTIALS",
                        "The username or password is incorrect.",
                        request,
                        response));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegistrationRequest registration,
            HttpServletRequest request,
            HttpServletResponse response) {
        try {
            var session = sessions.register(
                    registration.username(),
                    registration.displayName(),
                    registration.password());
            return ResponseEntity.status(HttpStatus.CREATED).body(new LoginResponse(
                    session.accessToken(),
                    "Bearer",
                    session.username(),
                    session.displayName(),
                    sessions.expiresInSeconds(session.expiresAt())));
        } catch (DuplicateLocalAccountException exception) {
            ProblemDetail problem = problemFactory.create(
                    HttpStatus.CONFLICT,
                    "ACCOUNT_EXISTS",
                    "An account already exists for this username.",
                    request,
                    response);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(problem);
        } catch (InvalidLocalPasswordException exception) {
            ProblemDetail problem = problemFactory.create(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_PASSWORD",
                    "Password must be no more than 72 UTF-8 bytes.",
                    request,
                    response);
            return ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(problem);
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @Valid @RequestBody ResetPasswordRequest resetRequest,
            HttpServletRequest request,
            HttpServletResponse response) {
        try {
            return sessions.resetPassword(
                            resetRequest.username(),
                            resetRequest.currentPassword(),
                            resetRequest.newPassword())
                    .<ResponseEntity<?>>map(session -> ResponseEntity.ok(new LoginResponse(
                            session.accessToken(),
                            "Bearer",
                            session.username(),
                            session.displayName(),
                            sessions.expiresInSeconds(session.expiresAt()))))
                    .orElseGet(() -> unauthorized(
                            "INVALID_CREDENTIALS",
                            "The username or current password is incorrect.",
                            request,
                            response));
        } catch (InvalidLocalPasswordException exception) {
            ProblemDetail problem = problemFactory.create(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_PASSWORD",
                    "New password must be no more than 72 UTF-8 bytes.",
                    request,
                    response);
            return ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(problem);
        }
    }

    @GetMapping("/session")
    public ResponseEntity<?> session(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            HttpServletRequest request,
            HttpServletResponse response) {
        return sessions.findSession(tokenFrom(authorization))
                .<ResponseEntity<?>>map(session -> ResponseEntity.ok(new SessionResponse(
                        session.username(),
                        session.displayName(),
                        sessions.expiresInSeconds(session.expiresAt()))))
                .orElseGet(() -> unauthorized(
                        "SESSION_EXPIRED",
                        "The local development session is no longer valid.",
                        request,
                        response));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        sessions.revoke(tokenFrom(authorization));
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ProblemDetail> unauthorized(
            String code,
            String detail,
            HttpServletRequest request,
            HttpServletResponse response) {
        ProblemDetail problem = problemFactory.create(HttpStatus.UNAUTHORIZED, code, detail, request, response);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private String tokenFrom(String authorization) {
        return authorization.startsWith("Bearer ")
                ? authorization.substring("Bearer ".length())
                : "";
    }

    public record LoginRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,64}") String username,
            @NotBlank @Size(max = 72) String password) {
    }

    public record RegistrationRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,64}") String username,
            @NotBlank @Size(max = 120) String displayName,
            @NotBlank @Size(min = 12, max = 72) String password) {
    }

    public record LoginResponse(
            String accessToken,
            String tokenType,
            String username,
            String displayName,
            long expiresIn) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9._-]{3,64}") String username,
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 12, max = 72) String newPassword) {
    }

    public record SessionResponse(String username, String displayName, long expiresIn) {
    }
}
