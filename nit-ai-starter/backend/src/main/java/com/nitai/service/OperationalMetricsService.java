package com.nitai.service;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.stereotype.Service;

/**
 * In-memory operational metrics for request latency/errors, AI provider calls,
 * channel outcomes, and database readiness without storing personal data or secrets.
 */
@Service
public class OperationalMetricsService {

    private final LongAdder totalRequests = new LongAdder();
    private final LongAdder clientErrorRequests = new LongAdder();
    private final LongAdder serverErrorRequests = new LongAdder();
    private final LongAdder totalRequestLatencyMs = new LongAdder();
    private final AtomicLong maxRequestLatencyMs = new AtomicLong(0);
    private final ConcurrentHashMap<String, ProviderCounters> providerStats = new ConcurrentHashMap<>();

    public void recordHttpRequest(int status, long durationMs) {
        totalRequests.increment();
        if (status >= 500) {
            serverErrorRequests.increment();
        } else if (status >= 400) {
            clientErrorRequests.increment();
        }
        long safeDuration = Math.max(0L, durationMs);
        totalRequestLatencyMs.add(safeDuration);
        maxRequestLatencyMs.accumulateAndGet(safeDuration, Math::max);
    }

    public void recordProviderCall(String provider, boolean success, long durationMs) {
        if (provider == null || provider.isBlank()) {
            return;
        }
        String key = provider.trim().toLowerCase();
        ProviderCounters counters = providerStats.computeIfAbsent(key, ignored -> new ProviderCounters());
        if (success) {
            counters.success.increment();
        } else {
            counters.failure.increment();
        }
        counters.totalLatencyMs.add(Math.max(0L, durationMs));
        counters.lastOutcome = success ? "UP" : "DEGRADED";
    }

    public MetricsSnapshot snapshot(
            boolean databaseReady,
            long dispatchingCount,
            long unknownCount,
            long succeededCount,
            long failedCount) {
        long requests = totalRequests.sum();
        long clientErrors = clientErrorRequests.sum();
        long serverErrors = serverErrorRequests.sum();
        long totalLatency = totalRequestLatencyMs.sum();
        double avgLatencyMs = requests == 0 ? 0.0 : Math.round((totalLatency * 10.0) / requests) / 10.0;
        double serverErrorRate = requests == 0 ? 0.0 : Math.round((serverErrors * 10000.0) / requests) / 10000.0;

        Map<String, ProviderMetric> providers = new TreeMap<>();
        providerStats.forEach((key, counters) -> {
            long ok = counters.success.sum();
            long err = counters.failure.sum();
            long calls = ok + err;
            double providerAvg = calls == 0 ? 0.0 : Math.round((counters.totalLatencyMs.sum() * 10.0) / calls) / 10.0;
            providers.put(key, new ProviderMetric(ok, err, providerAvg, counters.lastOutcome));
        });

        return new MetricsSnapshot(
                databaseReady ? "READY" : "UNAVAILABLE",
                new HttpMetrics(requests, clientErrors, serverErrors, serverErrorRate, avgLatencyMs,
                        maxRequestLatencyMs.get()),
                providers,
                new ChannelMetrics(succeededCount, failedCount, unknownCount, dispatchingCount));
    }

    private static final class ProviderCounters {
        private final LongAdder success = new LongAdder();
        private final LongAdder failure = new LongAdder();
        private final LongAdder totalLatencyMs = new LongAdder();
        private volatile String lastOutcome = "UNKNOWN";
    }

    public record HttpMetrics(
            long totalRequests,
            long clientErrorRequests,
            long serverErrorRequests,
            double serverErrorRate,
            double avgLatencyMs,
            long maxLatencyMs) {
    }

    public record ProviderMetric(
            long successCount,
            long failureCount,
            double avgLatencyMs,
            String status) {
    }

    public record ChannelMetrics(
            long succeededCount,
            long failedCount,
            long unknownCount,
            long dispatchingCount) {
    }

    public record MetricsSnapshot(
            String databaseReadiness,
            HttpMetrics http,
            Map<String, ProviderMetric> providers,
            ChannelMetrics outboundChannels) {
    }
}
