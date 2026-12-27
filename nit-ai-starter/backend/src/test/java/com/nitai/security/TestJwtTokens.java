package com.nitai.security;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

public final class TestJwtTokens {

    public static final String ISSUER = "https://issuer.test/";
    public static final String AUDIENCE = "nitai-test-api";
    public static final String OWNER_SUBJECT = "auth0|nitai-test-owner";

    private static final KeyPair TEST_KEY_PAIR = generateKeyPair();

    private TestJwtTokens() {
    }

    public static JwtDecoder decoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) TEST_KEY_PAIR.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> jwt.getAudience().contains(AUDIENCE)
                ? OAuth2TokenValidatorResult.success()
                : invalidToken("Token audience is not accepted.");
        OAuth2TokenValidator<Jwt> ownerValidator = jwt -> OWNER_SUBJECT.equals(jwt.getSubject())
                ? OAuth2TokenValidatorResult.success()
                : invalidToken("Token subject is not authorized.");
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                audienceValidator,
                ownerValidator));
        return decoder;
    }

    public static String ownerToken(String scope) {
        return token(TEST_KEY_PAIR, OWNER_SUBJECT, ISSUER, AUDIENCE, scope, Instant.now().plusSeconds(300));
    }

    public static String token(String subject, String issuer, String audience, String scope, Instant expiresAt) {
        return token(TEST_KEY_PAIR, subject, issuer, audience, scope, expiresAt);
    }

    public static String tokenFromUntrustedKey(String scope) {
        return token(generateKeyPair(), OWNER_SUBJECT, ISSUER, AUDIENCE, scope, Instant.now().plusSeconds(300));
    }

    private static String token(
            KeyPair signingKeyPair,
            String subject,
            String issuer,
            String audience,
            String scope,
            Instant expiresAt) {
        RSAKey jwk = new RSAKey.Builder((RSAPublicKey) signingKeyPair.getPublic())
                .privateKey((java.security.interfaces.RSAPrivateKey) signingKeyPair.getPrivate())
                .keyID("test-signing-key")
                .build();

        JwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableJWKSet<SecurityContext>(new JWKSet(jwk)));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .audience(List.of(audience))
                .issuedAt(expiresAt.isBefore(now) ? expiresAt.minusSeconds(120) : now.minusSeconds(10))
                .expiresAt(expiresAt)
                .claim("scope", scope)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-signing-key").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static OAuth2TokenValidatorResult invalidToken(String description) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
    }
}
