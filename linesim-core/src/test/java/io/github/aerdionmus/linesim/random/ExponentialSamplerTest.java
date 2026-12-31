package io.github.aerdionmus.linesim.random;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExponentialSamplerTest {

    @Test
    void rejectsZeroRate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ExponentialSampler(0.0, new SplittableRandom(1L))
        );
    }

    @Test
    void rejectsNegativeRate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ExponentialSampler(-1.0, new SplittableRandom(1L))
        );
    }

    @Test
    void rejectsNanRate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ExponentialSampler(Double.NaN, new SplittableRandom(1L))
        );
    }

    @Test
    void rejectsPositiveInfinityRate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ExponentialSampler(
                        Double.POSITIVE_INFINITY,
                        new SplittableRandom(1L)
                )
        );
    }

    @Test
    void rejectsNegativeInfinityRate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ExponentialSampler(
                        Double.NEGATIVE_INFINITY,
                        new SplittableRandom(1L)
                )
        );
    }

    @Test
    void rejectsNullRandomGenerator() {
        assertThrows(NullPointerException.class, () -> new ExponentialSampler(1.0, null));
    }

    @Test
    void generatedDurationsAreFiniteAndStrictlyPositive() {
        ExponentialSampler sampler = new ExponentialSampler(2.0, new SplittableRandom(42L));

        for (int i = 0; i < 1_000; i++) {
            double value = sampler.sample().value();
            assertTrue(Double.isFinite(value));
            assertTrue(value > 0.0);
        }
    }

    @Test
    void identicalSeedsProduceIdenticalSamples() {
        ExponentialSampler first = new ExponentialSampler(2.0, new SplittableRandom(123L));
        ExponentialSampler second = new ExponentialSampler(2.0, new SplittableRandom(123L));

        for (int i = 0; i < 100; i++) {
            assertEquals(first.sample(), second.sample());
        }
    }

    @Test
    void sampleMeanIsWithinTwoPercentOfAnalyticalMean() {
        ExponentialSampler sampler = new ExponentialSampler(2.0, new SplittableRandom(0x5EEDL));
        double sum = 0.0;
        int sampleCount = 100_000;

        for (int i = 0; i < sampleCount; i++) {
            sum += sampler.sample().value();
        }

        double sampleMean = sum / sampleCount;
        assertTrue(
                Math.abs(sampleMean - 0.5) <= 0.5 * 0.02,
                () -> "Expected sample mean near 0.5, got " + sampleMean
        );
    }

    @Test
    void replacesZeroUniformDrawAndReturnsFiniteDuration() {
        SimDuration sample = new ExponentialSampler(1.0, fixedGenerator(0.0)).sample();

        assertTrue(Double.isFinite(sample.value()));
        assertTrue(sample.value() > 0.0);
    }

    @Test
    void rejectsSampleThatOverflowsDurationRange() {
        ExponentialSampler sampler = new ExponentialSampler(
                Double.MIN_VALUE,
                fixedGenerator(0.5)
        );

        assertThrows(IllegalStateException.class, sampler::sample);
    }

    @Test
    void rejectsSampleThatUnderflowsToZero() {
        ExponentialSampler sampler = new ExponentialSampler(
                Double.MAX_VALUE,
                fixedGenerator(Math.nextDown(1.0))
        );

        assertThrows(IllegalStateException.class, sampler::sample);
    }

    private static RandomGenerator fixedGenerator(double value) {
        return new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0L;
            }

            @Override
            public double nextDouble() {
                return value;
            }
        };
    }
}
