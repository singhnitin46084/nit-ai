package com.nitai.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.nitai.entity.LocalAccount;
import com.nitai.repository.LocalAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("local")
public class LocalDevelopmentSessionService {

    private static final Duration SESSION_LIFETIME = Duration.ofHours(8);

    private final LocalAccountRepository accounts;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();
    private final ConcurrentMap<String, LocalSession> sessions = new ConcurrentHashMap<>();

    public LocalDevelopmentSessionService(LocalAccountRepository accounts) {
        this.accounts = accounts;
    }

    public Optional<IssuedSession> authenticate(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return Optional.empty();
        }
        Optional<LocalAccount> account = accounts.findByUsernameIgnoreCase(normalizeUsername(username));
        if (account.isEmpty() || !passwordEncoder.matches(password, account.get().getPasswordHash())) {
            return Optional.empty();
        }
        return Optional.of(issueSession(account.get()));
    }

    @Transactional
    public IssuedSession register(String username, String displayName, String password) {
        String normalizedUsername = normalizeUsername(username);
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidLocalPasswordException();
        }
        if (accounts.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new DuplicateLocalAccountException();
        }

        LocalAccount account = new LocalAccount(
                normalizedUsername,
                displayName.trim(),
                passwordEncoder.encode(password),
                LocalDateTime.now());
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateLocalAccountException();
        }
        return issueSession(account);
    }

    @Transactional
    public Optional<IssuedSession> resetPassword(String username, String currentPassword, String newPassword) {
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidLocalPasswordException();
        }
        String normalizedUsername = normalizeUsername(username);
        Optional<LocalAccount> account = accounts.findByUsernameIgnoreCase(normalizedUsername);
        if (account.isEmpty()
                || currentPassword.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(currentPassword, account.get().getPasswordHash())) {
            return Optional.empty();
        }
        account.get().setPasswordHash(passwordEncoder.encode(newPassword));
        accounts.saveAndFlush(account.get());
        sessions.entrySet().removeIf(entry -> normalizedUsername.equals(entry.getValue().username()));
        return Optional.of(issueSession(account.get()));
    }

    private IssuedSession issueSession(LocalAccount account) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        LocalSession session = new LocalSession(account.getUsername(), account.getDisplayName(), expiresAt);
        sessions.put(token, session);
        return new IssuedSession(token, session.username(), session.displayName(), expiresAt);
    }

    private String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public Optional<LocalSession> findSession(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        LocalSession session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (!session.expiresAt().isAfter(Instant.now())) {
            sessions.remove(token, session);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    public boolean revoke(String token) {
        return token != null && sessions.remove(token) != null;
    }

    public long expiresInSeconds(Instant expiresAt) {
        return Math.max(0, Duration.between(Instant.now(), expiresAt).toSeconds());
    }

    public record LocalSession(String username, String displayName, Instant expiresAt) {
    }

    public record IssuedSession(String accessToken, String username, String displayName, Instant expiresAt) {
    }

    public static class DuplicateLocalAccountException extends RuntimeException {
    }

    public static class InvalidLocalPasswordException extends RuntimeException {
    }
}
