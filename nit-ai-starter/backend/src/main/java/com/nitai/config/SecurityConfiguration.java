package com.nitai.config;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.nitai.error.ApiSecurityErrorHandler;
import com.nitai.security.ApiRateLimitFilter;
import com.nitai.security.LocalDevelopmentBearerFilter;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") String configuredOrigins) {
        List<String> allowedOrigins = Arrays.stream(configuredOrigins.split(","))
                .map(origin -> origin == null ? null : origin.trim())
                .filter(Objects::nonNull)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (allowedOrigins.isEmpty() || allowedOrigins.contains("*")) {
            throw new IllegalStateException("Configure one or more explicit CORS origins; wildcard origins are not allowed.");
        }

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        configuration.setExposedHeaders(List.of("X-Correlation-ID", "Retry-After", "X-RateLimit-Limit", "X-RateLimit-Remaining"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    @Bean
    @Profile("!local")
    public SecurityFilterChain authenticatedApi(
            HttpSecurity http,
            ApiSecurityErrorHandler errorHandler,
            ApiRateLimitFilter apiRateLimitFilter) throws Exception {
        applySecurityHeaders(http);
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .addFilterBefore(apiRateLimitFilter, AnonymousAuthenticationFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/health/ready").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/messages", "/api/v1/messages/**")
                        .hasAuthority("SCOPE_messages:read")
                        .requestMatchers(HttpMethod.POST, "/api/v1/messages/*/draft")
                        .hasAuthority("SCOPE_messages:draft")
                        .requestMatchers(HttpMethod.POST, "/api/v1/messages/*/whatsapp", "/api/v1/messages/*/call")
                        .hasAuthority("SCOPE_channels:send")
                        .requestMatchers(HttpMethod.POST, "/api/v1/ai/chat", "/api/v1/ai/image")
                        .hasAuthority("SCOPE_providers:chat")
                        .requestMatchers(HttpMethod.GET, "/api/v1/outbound-actions/**")
                        .hasAuthority("SCOPE_channels:send")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/outbound-actions/*/reconciliation")
                        .hasAuthority("SCOPE_channels:send")
                        .requestMatchers(HttpMethod.POST, "/api/v1/messages")
                        .hasAuthority("SCOPE_messages:write")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/messages/*/status")
                        .hasAuthority("SCOPE_messages:review")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/messages/**")
                        .hasAuthority("SCOPE_messages:delete")
                        .requestMatchers(HttpMethod.GET, "/api/v1/ai/providers")
                        .hasAuthority("SCOPE_providers:read")
                        .requestMatchers(HttpMethod.GET, "/api/v1/channels/status")
                        .hasAuthority("SCOPE_channels:read")
                        .requestMatchers(HttpMethod.GET, "/api/v1/activity", "/api/v1/metrics")
                        .hasAuthority("SCOPE_activity:read")
                        .requestMatchers("/api/v1/**").denyAll()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> {}))
                .build();
    }

    @Bean
    @Profile("local")
    public SecurityFilterChain loopbackLocalApi(
            HttpSecurity http,
            ApiSecurityErrorHandler errorHandler,
            ApiRateLimitFilter apiRateLimitFilter,
            LocalDevelopmentBearerFilter localDevelopmentBearerFilter) throws Exception {
        applySecurityHeaders(http);
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {})
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(localDevelopmentBearerFilter, AnonymousAuthenticationFilter.class)
                .addFilterBefore(apiRateLimitFilter, LocalDevelopmentBearerFilter.class)
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/health/ready").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/local/login",
                                "/api/v1/auth/local/register",
                                "/api/v1/auth/local/reset-password").permitAll()
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().denyAll())
                .build();
    }

    private void applySecurityHeaders(HttpSecurity http) throws Exception {
        http.headers(headers -> headers
                .frameOptions(frame -> frame.deny())
                .contentTypeOptions(Customizer.withDefaults())
                .referrerPolicy(referrer -> referrer
                        .policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .permissionsPolicyHeader(permissions -> permissions
                        .policy("camera=(), microphone=(), geolocation=()"))
                .contentSecurityPolicy(csp -> csp
                        .policyDirectives("default-src 'self'; frame-ancestors 'none'; object-src 'none'")));
    }

    @Bean
    @Profile("local")
    SmartInitializingSingleton requireLoopbackOnlyForLocalProfile(
            Environment environment,
            @Value("${server.address:}") String serverAddress,
            @Value("${nit.allow.lan.access:false}") boolean allowLanAccess) {
        return () -> {
            boolean hasNonLocalProfile = Arrays.stream(environment.getActiveProfiles())
                    .anyMatch(profile -> !"local".equals(profile));
            if (hasNonLocalProfile || serverAddress.isBlank()) {
                throw new IllegalStateException("The local unauthenticated profile must be used alone and bind to loopback.");
            }
            if (allowLanAccess) {
                return;
            }
            try {
                boolean allAddressesAreLoopback = Arrays.stream(InetAddress.getAllByName(serverAddress))
                        .allMatch(addr -> addr != null && addr.isLoopbackAddress());
                if (!allAddressesAreLoopback) {
                    throw new IllegalStateException("The local unauthenticated profile must bind only to loopback. Set nit.allow.lan.access=true to allow LAN access.");
                }
            } catch (java.net.UnknownHostException exception) {
                throw new IllegalStateException("The local server address must resolve to loopback.", exception);
            }
        };
    }

    @Bean
    @Profile("!local")
    @ConditionalOnMissingBean(JwtDecoder.class)
    public JwtDecoder ownerJwtDecoder(
            @Value("${security.auth.issuer-uri}") String issuer,
            @Value("${security.auth.audience}") String audience,
            @Value("${security.auth.owner-subject}") String ownerSubject) {
        if (issuer.isBlank() || audience.isBlank() || ownerSubject.isBlank() || !issuer.startsWith("https://")) {
            throw new IllegalStateException(
                    "AUTH_ISSUER_URI, AUTH_AUDIENCE, and AUTH_OWNER_SUBJECT must be configured for protected profiles.");
        }

        String jwksUri = issuer.endsWith("/")
                ? issuer + ".well-known/jwks.json"
                : issuer + "/.well-known/jwks.json";
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> jwt.getAudience().contains(audience)
                ? OAuth2TokenValidatorResult.success()
                : invalidToken("Token audience is not accepted.");
        OAuth2TokenValidator<Jwt> ownerValidator = jwt -> ownerSubject.equals(jwt.getSubject())
                ? OAuth2TokenValidatorResult.success()
                : invalidToken("Token subject is not authorized.");
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                audienceValidator,
                ownerValidator));
        return decoder;
    }

    private static OAuth2TokenValidatorResult invalidToken(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
    }
}
