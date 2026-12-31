package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MM1ConfigTest {

    @Test
    void rejectsInvalidArrivalRates() {
        assertThrows(IllegalArgumentException.class, () -> config(0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> config(-1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> config(Double.NaN, 1.0));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.POSITIVE_INFINITY, 1.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.NEGATIVE_INFINITY, 1.0)
        );
    }

    @Test
    void rejectsInvalidServiceRates() {
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.POSITIVE_INFINITY)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.NEGATIVE_INFINITY)
        );
    }

    @Test
    void rejectsNullDurations() {
        assertThrows(
                NullPointerException.class,
                () -> new MM1Config(1.0, 2.0, null, duration(1.0), 1L)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MM1Config(1.0, 2.0, duration(0.0), null, 1L)
        );
    }

    @Test
    void rejectsZeroMeasurementDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Config(1.0, 2.0, duration(0.0), duration(0.0), 1L)
        );
    }

    @Test
    void acceptsZeroWarmUpDuration() {
        assertDoesNotThrow(() -> config(1.0, 2.0));
    }

    @Test
    void rejectsUnrepresentableCombinedHorizon() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Config(
                        1.0,
                        2.0,
                        duration(1_000_000_000_000_000.0),
                        duration(0.001),
                        1L
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Config(
                        1.0,
                        2.0,
                        duration(Double.MAX_VALUE),
                        duration(Double.MAX_VALUE),
                        1L
                )
        );
    }

    @Test
    void allowsUnstableFiniteHorizonConfiguration() {
        assertDoesNotThrow(() -> config(2.0, 1.0));
    }

    private static MM1Config config(double arrivalRate, double serviceRate) {
        return new MM1Config(arrivalRate, serviceRate, duration(0.0), duration(1.0), 1L);
    }

    private static SimDuration duration(double value) {
        return new SimDuration(value);
    }
}
