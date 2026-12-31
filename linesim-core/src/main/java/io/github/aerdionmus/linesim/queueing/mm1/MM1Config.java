package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;

import java.util.Objects;

/**
 * Immutable configuration for a finite-horizon M/M/1 simulation.
 *
 * @param arrivalRate arrival event rate in inverse simulation-time units
 * @param serviceRate service event rate in inverse simulation-time units
 * @param warmUpDuration warm-up interval before time-weighted measurement
 * @param measurementDuration duration of the measurement interval
 * @param seed master seed for the separate random streams
 */
public record MM1Config(
        double arrivalRate,
        double serviceRate,
        SimDuration warmUpDuration,
        SimDuration measurementDuration,
        long seed
) {

    public MM1Config {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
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
