package com.iyensoft.loadtest.controlplane.domain;

/**
 * One stored result value. {@code scope} is {@code run} for whole-run values, otherwise e.g.
 * {@code worker:k6-1} or {@code tenant:acme}; {@code stat} is avg, min, med, p90, p95, p99, max, count, rate,
 * value or delta.
 */
public record RunMetric(String metricKey, String scope, String stat, double value) {
}
