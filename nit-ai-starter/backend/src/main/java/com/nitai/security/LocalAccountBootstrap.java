package com.nitai.security;

import java.time.LocalDateTime;
import java.util.Locale;

import com.nitai.entity.LocalAccount;
import com.nitai.repository.LocalAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class LocalAccountBootstrap implements ApplicationRunner {

    private final LocalAccountRepository accounts;
    private final String username;
    private final String password;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public LocalAccountBootstrap(
            LocalAccountRepository accounts,
            @Value("${security.local.bootstrap.username:}") String username,
            @Value("${security.local.bootstrap.password:}") String password) {
        this.accounts = accounts;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean hasUsername = !username.isBlank();
        boolean hasPassword = !password.isBlank();
        if (!hasUsername && !hasPassword) {
            return;
        }
        if (hasUsername != hasPassword) {
            throw new IllegalStateException("Configure both local bootstrap account values or leave both empty.");
        }

        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        if (!normalizedUsername.matches("[a-z0-9._-]{3,64}")) {
            throw new IllegalStateException("The local bootstrap username has an invalid format.");
        }
        if (accounts.existsByUsernameIgnoreCase(normalizedUsername)) {
            return;
        }

        accounts.saveAndFlush(new LocalAccount(
                normalizedUsername,
                normalizedUsername,
                passwordEncoder.encode(password),
                LocalDateTime.now()));
    }
}
