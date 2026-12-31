package io.github.aerdionmus.linesim.random;

import io.github.aerdionmus.linesim.engine.SimDuration;

import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Samples exponential durations using a caller-supplied random generator.
 */
public final class ExponentialSampler {

    private final double rate;
    private final RandomGenerator randomGenerator;

    /**
     * Creates a sampler for an exponential event rate in inverse simulation-time units.
     *
     * @param rate the strictly positive, finite event rate
     * @param randomGenerator the random generator used for sampling
     * @throws IllegalArgumentException if {@code rate} is not positive and finite
     * @throws NullPointerException if {@code randomGenerator} is null
     */
    public ExponentialSampler(double rate, RandomGenerator randomGenerator) {
        if (!Double.isFinite(rate) || rate <= 0.0) {
            throw new IllegalArgumentException("Exponential event rate must be positive and finite");
        }
        this.rate = rate;
        this.randomGenerator = Objects.requireNonNull(randomGenerator, "randomGenerator");
    }

    /**
     * Draws one duration using inverse-transform sampling.
     *
     * @return a finite, strictly positive exponential duration
     * @throws IllegalStateException if the generator returns a value outside its contract or
     *     the sampled duration is not representable as a finite positive double
     */
    public SimDuration sample() {
        double uniform = randomGenerator.nextDouble();
        if (!Double.isFinite(uniform) || uniform < 0.0 || uniform >= 1.0) {
            throw new IllegalStateException("Random generator returned a value outside [0, 1)");
        }
        if (uniform == 0.0) {
            uniform = Double.MIN_VALUE;
        }

        double sampledValue = -Math.log(uniform) / rate;
        if (!Double.isFinite(sampledValue) || sampledValue <= 0.0) {
            throw new IllegalStateException(
                    "Sampled exponential duration is not representable as a finite positive double"
            );
        }
        return new SimDuration(sampledValue);
    }
}
