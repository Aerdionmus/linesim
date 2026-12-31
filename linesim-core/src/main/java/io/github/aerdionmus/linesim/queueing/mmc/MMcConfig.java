package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;

import java.util.Objects;

/**
 * Immutable configuration for a finite-horizon M/M/c simulation.
 *
 * @param arrivalRate arrival event rate in inverse simulation-time units
 * @param serviceRate service rate of each server in inverse simulation-time units
 * @param serverCount number of parallel servers
 * @param warmUpDuration warm-up interval before measurement
 * @param measurementDuration duration of the measurement interval
 * @param seed master seed for deterministic random streams
 */
public record MMcConfig(
        double arrivalRate,
        double serviceRate,
        int serverCount,
        SimDuration warmUpDuration,
        SimDuration measurementDuration,
        long seed
) {

    public MMcConfig {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
        if (serverCount <= 0) {
            throw new IllegalArgumentException("serverCount must be positive");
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
