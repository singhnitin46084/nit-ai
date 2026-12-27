package com.nitai.security;

import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public final class TestOwnerRequest {

    private static final String ALL_SCOPES = String.join(" ",
            "messages:read",
            "messages:write",
            "messages:draft",
            "messages:review",
            "messages:delete",
            "providers:read",
            "providers:chat",
            "channels:read",
            "channels:send",
            "activity:read");

    private TestOwnerRequest() {
    }

    public static RequestPostProcessor authenticatedOwner() {
        return authenticatedOwner(TestJwtTokens.OWNER_SUBJECT);
    }

    public static RequestPostProcessor authenticatedOwner(String subject) {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(jwt -> jwt
                        .issuer(TestJwtTokens.ISSUER)
                        .subject(subject)
                        .audience(java.util.List.of(TestJwtTokens.AUDIENCE))
                        .claim("scope", ALL_SCOPES));
    }
}
