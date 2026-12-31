package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;

import java.util.Objects;

/**
 * Immutable stationary theoretical metrics for a stable M/M/c queue.
 *
 * @param utilization fraction of total service capacity used by offered traffic
 * @param averageNumberInSystem expected number of customers waiting or in service
 * @param averageQueueLength expected number of customers waiting for service
 * @param averageTimeInSystem expected time in the system, in simulation-time units
 * @param averageWaitingTime expected pre-service waiting time, in simulation-time units
 * @param throughput theoretical departure rate in customers per simulation-time unit
 * @param probabilityOfWaiting probability that an arrival must wait for a server
 */
public record MMcTheoreticalMetrics(
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        SimDuration averageTimeInSystem,
        SimDuration averageWaitingTime,
        double throughput,
        double probabilityOfWaiting
) {

    public MMcTheoreticalMetrics {
        requireFiniteNonNegative(averageNumberInSystem, "averageNumberInSystem");
        requireFiniteNonNegative(averageQueueLength, "averageQueueLength");
        requireFiniteNonNegative(throughput, "throughput");
        Objects.requireNonNull(averageTimeInSystem, "averageTimeInSystem");
        Objects.requireNonNull(averageWaitingTime, "averageWaitingTime");

        if (!Double.isFinite(utilization) || utilization <= 0.0 || utilization >= 1.0) {
            throw new IllegalArgumentException("utilization must be finite and in (0, 1)");
        }
        if (!Double.isFinite(probabilityOfWaiting)
                || probabilityOfWaiting < 0.0
                || probabilityOfWaiting > 1.0) {
            throw new IllegalArgumentException("probabilityOfWaiting must be finite and in [0, 1]");
        }
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
