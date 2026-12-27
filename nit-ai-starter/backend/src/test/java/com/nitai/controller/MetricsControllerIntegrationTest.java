package com.nitai.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nitai.security.TestOwnerRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MetricsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void metricsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedMetricsReportDatabaseReadinessHttpAndChannelCounts() throws Exception {
        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/metrics")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.databaseReadiness").value("READY"))
                .andExpect(jsonPath("$.http.totalRequests").isNumber())
                .andExpect(jsonPath("$.outboundChannels.unknownCount").isNumber());
    }
}
