package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable M/M/1 simulation results.
 *
 * <p>Throughput is {@code departuresDuringMeasurement} divided by the measurement duration.
 * The departure count includes all departures in {@code (warm-up end, measurement end]},
 * including warm-up customers. Utilization, average number in system, and average queue length
 * are time-weighted over the measurement interval only. Customer-time averages are means over
 * measurement-cohort customers and are collected through post-measurement draining.</p>
 *
 * @param config the configuration used for the simulation
 * @param measurementCohortArrivals arrivals in {@code (warm-up end, measurement end]}
 * @param completedMeasurementCohortCustomers completed customers from that cohort
 * @param departuresDuringMeasurement all departures in {@code (warm-up end, measurement end]}
 * @param throughput measurement-interval departures per measurement-time unit
 * @param utilization fraction of the measurement interval for which the server was busy
 * @param averageNumberInSystem time-weighted average system population
 * @param averageQueueLength time-weighted average waiting-queue population
 * @param averageTimeInSystem mean cohort customer time in the system, if any were observed
 * @param averageWaitingTime mean cohort customer waiting time, if any were observed
 */
public record MM1Result(
        MM1Config config,
        long measurementCohortArrivals,
        long completedMeasurementCohortCustomers,
        long departuresDuringMeasurement,
        double throughput,
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        Optional<SimDuration> averageTimeInSystem,
        Optional<SimDuration> averageWaitingTime
) {

    public MM1Result {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(averageTimeInSystem, "averageTimeInSystem");
        Objects.requireNonNull(averageWaitingTime, "averageWaitingTime");
        if (measurementCohortArrivals < 0
                || completedMeasurementCohortCustomers != measurementCohortArrivals) {
            throw new IllegalArgumentException("Invalid measurement-cohort customer counts");
        }
        if (departuresDuringMeasurement < 0) {
            throw new IllegalArgumentException("Departure count cannot be negative");
        }
        boolean hasCohortCustomers = measurementCohortArrivals > 0;
        if (averageTimeInSystem.isPresent() != hasCohortCustomers
                || averageWaitingTime.isPresent() != hasCohortCustomers) {
            throw new IllegalArgumentException(
                    "Customer-time averages must be present exactly when the cohort is non-empty"
            );
        }
        requireFiniteNonNegative(throughput, "throughput");
        requireFiniteNonNegative(utilization, "utilization");
        requireFiniteNonNegative(averageNumberInSystem, "averageNumberInSystem");
        requireFiniteNonNegative(averageQueueLength, "averageQueueLength");
        if (utilization > 1.0) {
            throw new IllegalArgumentException("Utilization cannot exceed one");
        }
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
