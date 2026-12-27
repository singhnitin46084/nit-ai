package com.nitai.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@TestConfiguration(proxyBeanMethods = false)
public class MockRestClientConfiguration {

    @Bean
    MockRestClientInfrastructure mockRestClientInfrastructure() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new MockRestClientInfrastructure(builder, server);
    }

    @Bean
    @Primary
    RestClient.Builder mockRestClientBuilder(MockRestClientInfrastructure infrastructure) {
        return infrastructure.builder();
    }

    @Bean
    MockRestServiceServer mockRestServiceServer(MockRestClientInfrastructure infrastructure) {
        return infrastructure.server();
    }

    public record MockRestClientInfrastructure(
            RestClient.Builder builder, MockRestServiceServer server) {
    }
}
