package com.nitai.controller;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;

import com.nitai.entity.OutboundActionState;
import com.nitai.repository.OutboundActionRepository;
import com.nitai.service.OperationalMetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MetricsController {

    private final DataSource dataSource;
    private final OutboundActionRepository outboundActionRepository;
    private final OperationalMetricsService metricsService;

    public MetricsController(
            DataSource dataSource,
            OutboundActionRepository outboundActionRepository,
            OperationalMetricsService metricsService) {
        this.dataSource = dataSource;
        this.outboundActionRepository = outboundActionRepository;
        this.metricsService = metricsService;
    }

    @GetMapping("/metrics")
    public OperationalMetricsService.MetricsSnapshot metrics() {
        boolean dbReady = false;
        try (Connection connection = dataSource.getConnection()) {
            dbReady = connection.isValid(2);
        } catch (SQLException ignored) {
            dbReady = false;
        }
        return metricsService.snapshot(
                dbReady,
                outboundActionRepository.countByState(OutboundActionState.DISPATCHING),
                outboundActionRepository.countByState(OutboundActionState.UNKNOWN),
                outboundActionRepository.countByState(OutboundActionState.SUCCEEDED),
                outboundActionRepository.countByState(OutboundActionState.FAILED));
    }
}
