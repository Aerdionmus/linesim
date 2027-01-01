package io.github.aerdionmus.linesim.queueing.mm1k;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Immutable finite-horizon M/M/1/K simulation results.
 *
 * <p>Arrival and blocking counts describe offered arrivals in {@code (warm-up end,
 * measurement end]}. Throughput counts all departures in that interval. Time-weighted
 * metrics cover only the measurement interval; customer-time averages cover accepted cohort
 * customers through post-measurement draining.</p>
 *
 * @param config configuration used for the simulation
 * @param offeredMeasurementCohortArrivals offered arrivals in the measurement interval
 * @param acceptedMeasurementCohortArrivals cohort arrivals admitted into the system
 * @param blockedMeasurementCohortArrivals cohort arrivals rejected at system capacity
 * @param completedAcceptedCohortCustomers completed accepted cohort customers
 * @param departuresDuringMeasurement all departures in the measurement interval
 * @param throughput departures per measurement-time unit
 * @param utilization fraction of the measurement interval the server was busy
 * @param averageNumberInSystem time-weighted average total system population
 * @param averageQueueLength time-weighted average waiting-queue population
 * @param averageWaitingTime accepted cohort mean waiting time, if any were accepted
 * @param averageTimeInSystem accepted cohort mean time in system, if any were accepted
 */
public record MM1KResult(
        MM1KConfig config,
        long offeredMeasurementCohortArrivals,
        long acceptedMeasurementCohortArrivals,
        long blockedMeasurementCohortArrivals,
        long completedAcceptedCohortCustomers,
        long departuresDuringMeasurement,
        double throughput,
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        OptionalDouble averageWaitingTime,
        OptionalDouble averageTimeInSystem
) {

    public MM1KResult {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(averageWaitingTime, "averageWaitingTime");
        Objects.requireNonNull(averageTimeInSystem, "averageTimeInSystem");

        if (offeredMeasurementCohortArrivals < 0
                || acceptedMeasurementCohortArrivals < 0
                || blockedMeasurementCohortArrivals < 0
                || acceptedMeasurementCohortArrivals > offeredMeasurementCohortArrivals
                || blockedMeasurementCohortArrivals
                        != offeredMeasurementCohortArrivals - acceptedMeasurementCohortArrivals) {
            throw new IllegalArgumentException("Invalid offered, accepted, or blocked counts");
        }
        if (completedAcceptedCohortCustomers != acceptedMeasurementCohortArrivals) {
            throw new IllegalArgumentException(
                    "Accepted cohort arrivals and completions must balance"
            );
        }
        if (departuresDuringMeasurement < 0) {
            throw new IllegalArgumentException("Departure count cannot be negative");
        }

        boolean hasOfferedArrivals = offeredMeasurementCohortArrivals > 0;
        if (averageWaitingTime.isPresent() != (acceptedMeasurementCohortArrivals > 0)
                || averageTimeInSystem.isPresent() != (acceptedMeasurementCohortArrivals > 0)) {
            throw new IllegalArgumentException(
                    "Customer-time averages must be present exactly when customers were accepted"
            );
        }

        requireFiniteNonNegative(throughput, "throughput");
        requireFiniteNonNegative(utilization, "utilization");
        requireFiniteNonNegative(averageNumberInSystem, "averageNumberInSystem");
        requireFiniteNonNegative(averageQueueLength, "averageQueueLength");
        if (utilization > 1.0) {
            throw new IllegalArgumentException("Utilization cannot exceed one");
        }
        if (averageNumberInSystem > config.systemCapacity()
                || averageQueueLength > config.systemCapacity() - 1.0) {
            throw new IllegalArgumentException("Population metrics exceed system capacity");
        }
        if (hasOfferedArrivals && !Double.isFinite(
                blockedMeasurementCohortArrivals
                        / (double) offeredMeasurementCohortArrivals
        )) {
            throw new IllegalArgumentException("Blocking probability must be finite");
        }
        if (averageWaitingTime.isPresent()) {
            requireFiniteNonNegative(averageWaitingTime.getAsDouble(), "averageWaitingTime");
            requireFiniteNonNegative(averageTimeInSystem.getAsDouble(), "averageTimeInSystem");
        }
    }

    /**
     * Returns the blocked fraction of offered measurement-cohort arrivals.
     *
     * @return the blocking probability, or empty if no cohort arrivals were offered
     */
    public OptionalDouble blockingProbability() {
        if (offeredMeasurementCohortArrivals == 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(
                blockedMeasurementCohortArrivals
                        / (double) offeredMeasurementCohortArrivals
        );
    }

    private static void requireFiniteNonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be finite and non-negative");
        }
    }
}
