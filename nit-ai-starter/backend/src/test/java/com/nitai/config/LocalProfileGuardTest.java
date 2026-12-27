package com.nitai.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class LocalProfileGuardTest {

    private final SecurityConfiguration configuration = new SecurityConfiguration();

    @Test
    void acceptsLocalProfileOnlyWhenBoundToLoopback() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("local");

        assertThatCode(() -> configuration
                .requireLoopbackOnlyForLocalProfile(environment, "127.0.0.1", false)
                .afterSingletonsInstantiated())
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsLocalBypassWhenCombinedWithADeployableProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("local", "production");

        assertThatThrownBy(() -> configuration
                .requireLoopbackOnlyForLocalProfile(environment, "127.0.0.1", false)
                .afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsLocalBypassOnANonLoopbackAddress() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("local");

        assertThatThrownBy(() -> configuration
                .requireLoopbackOnlyForLocalProfile(environment, "0.0.0.0", false)
                .afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsWildcardCorsOriginAndNonHttpsAuthIssuerInProtectedProfile() {
        assertThatThrownBy(() -> configuration.corsConfigurationSource("*"))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> configuration.ownerJwtDecoder("http://insecure.example/", "nitai-api", "auth0|owner"))
                .isInstanceOf(IllegalStateException.class);
    }
}
