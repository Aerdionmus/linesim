package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;

import java.util.Objects;

/**
 * Immutable configuration for a finite-horizon M/M/1/K simulation.
 *
 * <p>{@code systemCapacity} includes the customer in service; the waiting room can hold at
 * most {@code systemCapacity - 1} customers. Arrivals finding all capacity occupied are
 * blocked and leave without retrying.</p>
 *
 * @param arrivalRate arrival event rate in inverse simulation-time units
 * @param serviceRate service rate in inverse simulation-time units
 * @param systemCapacity maximum total number of customers in service or waiting
 * @param warmUpDuration warm-up interval before measurement
 * @param measurementDuration duration of the measurement interval
 * @param seed master seed for deterministic random streams
 */
public record MM1KConfig(
        double arrivalRate,
        double serviceRate,
        int systemCapacity,
        SimDuration warmUpDuration,
        SimDuration measurementDuration,
        long seed
) {

    public MM1KConfig {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
        if (systemCapacity < 1) {
            throw new IllegalArgumentException("systemCapacity must be at least one");
        }
        Objects.requireNonNull(warmUpDuration, "warmUpDuration");
        Objects.requireNonNull(measurementDuration, "measurementDuration");
        if (measurementDuration.value() <= 0.0) {
            throw new IllegalArgumentException("Measurement duration must be positive");
        }

        SimTime.ZERO.plus(warmUpDuration).plus(measurementDuration);
    }

    private static void requirePositiveFiniteRate(double rate, String name) {
        if (!Double.isFinite(rate) || rate <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }
}
