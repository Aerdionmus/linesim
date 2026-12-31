package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Immutable results from a finite-horizon M/M/c simulation.
 *
 * <p>Throughput counts departures in {@code (warm-up end, measurement end]}. Time-weighted
 * population metrics cover only that measurement interval. Customer-time averages cover all
 * measurement-cohort customers, including those completed during post-measurement draining.</p>
 *
 * @param config configuration used for the simulation
 * @param measurementCohortArrivals arrivals in {@code (warm-up end, measurement end]}
 * @param completedMeasurementCohortCustomers completed customers from that cohort
 * @param departuresDuringMeasurement all departures in the measurement interval
 * @param measurementCohortCustomersWhoWaited cohort customers who joined the waiting queue
 * @param throughput departures per measurement-time unit
 * @param utilization average fraction of servers busy during the measurement interval
 * @param averageNumberInSystem time-weighted average number waiting or in service
 * @param averageQueueLength time-weighted average number waiting for service
 * @param averageTimeInSystem cohort mean time in the system, if the cohort is nonempty
 * @param averageWaitingTime cohort mean pre-service waiting time, if the cohort is nonempty
 */
public record MMcResult(
        MMcConfig config,
        long measurementCohortArrivals,
        long completedMeasurementCohortCustomers,
        long departuresDuringMeasurement,
        long measurementCohortCustomersWhoWaited,
        double throughput,
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        Optional<SimDuration> averageTimeInSystem,
        Optional<SimDuration> averageWaitingTime
) {

    public MMcResult {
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
        if (measurementCohortCustomersWhoWaited < 0
                || measurementCohortCustomersWhoWaited > measurementCohortArrivals) {
            throw new IllegalArgumentException("Invalid measurement-cohort waiting count");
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

    /**
     * Returns the fraction of measurement-cohort arrivals that waited for a server.
     *
     * @return the cohort waiting probability, or empty when no cohort customers arrived
     */
    public OptionalDouble probabilityOfWaiting() {
        if (measurementCohortArrivals == 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(
                measurementCohortCustomersWhoWaited / (double) measurementCohortArrivals
        );
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
