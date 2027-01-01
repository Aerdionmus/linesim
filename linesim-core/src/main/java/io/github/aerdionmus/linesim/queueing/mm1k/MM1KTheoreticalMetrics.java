package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;

import java.util.Objects;

/**
 * Immutable stationary theoretical metrics for a finite-capacity M/M/1/K queue.
 *
 * @param blockingProbability probability an arrival finds all {@code K} system places occupied
 * @param throughput admitted customers completed per simulation-time unit
 * @param utilization fraction of time the single server is busy
 * @param averageNumberInSystem expected number of customers in service or waiting
 * @param averageQueueLength expected number of customers waiting, excluding service
 * @param averageTimeInSystem expected time in service and any wait, in simulation-time units
 * @param averageWaitingTime expected pre-service wait, in simulation-time units
 */
public record MM1KTheoreticalMetrics(
        double blockingProbability,
        double throughput,
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        SimDuration averageTimeInSystem,
        SimDuration averageWaitingTime
) {

    public MM1KTheoreticalMetrics {
        requireFinite(blockingProbability, "blockingProbability");
        requireFinite(throughput, "throughput");
        requireFinite(utilization, "utilization");
        requireFinite(averageNumberInSystem, "averageNumberInSystem");
        requireFinite(averageQueueLength, "averageQueueLength");
        Objects.requireNonNull(averageTimeInSystem, "averageTimeInSystem");
        Objects.requireNonNull(averageWaitingTime, "averageWaitingTime");

        if (blockingProbability < 0.0 || blockingProbability > 1.0) {
            throw new IllegalArgumentException("blockingProbability must be in [0, 1]");
        }
        if (throughput <= 0.0) {
            throw new IllegalArgumentException("throughput must be positive");
        }
        if (utilization < 0.0 || utilization > 1.0) {
            throw new IllegalArgumentException("utilization must be in [0, 1]");
        }
        if (averageNumberInSystem < 0.0 || averageQueueLength < 0.0) {
            throw new IllegalArgumentException("Population metrics must be non-negative");
        }
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
