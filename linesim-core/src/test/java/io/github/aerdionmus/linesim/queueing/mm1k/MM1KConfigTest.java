package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MM1KConfigTest {

    @Test
    void acceptsValidAndOverloadedFiniteHorizonConfigurations() {
        MM1KConfig valid = config(0.8, 1.2, 5);
        MM1KConfig overloaded = config(2.0, 1.0, 3);

        assertEquals(5, valid.systemCapacity());
        assertEquals(2.0, overloaded.arrivalRate());
    }

    @Test
    void rejectsInvalidArrivalRates() {
        assertThrows(IllegalArgumentException.class, () -> config(0.0, 1.0, 2));
        assertThrows(IllegalArgumentException.class, () -> config(-1.0, 1.0, 2));
        assertThrows(IllegalArgumentException.class, () -> config(Double.NaN, 1.0, 2));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.POSITIVE_INFINITY, 1.0, 2)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.NEGATIVE_INFINITY, 1.0, 2)
        );
    }

    @Test
    void rejectsInvalidServiceRates() {
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 0.0, 2));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, -1.0, 2));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, Double.NaN, 2));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.POSITIVE_INFINITY, 2)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.NEGATIVE_INFINITY, 2)
        );
    }

    @Test
    void rejectsNonpositiveSystemCapacity() {
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 1.0, -1));
    }

    @Test
    void rejectsNullDurations() {
        assertThrows(
                NullPointerException.class,
                () -> new MM1KConfig(1.0, 1.0, 2, null, duration(1.0), 1L)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MM1KConfig(1.0, 1.0, 2, duration(0.0), null, 1L)
        );
    }

    @Test
    void rejectsZeroMeasurementAndNegativeWarmUpDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KConfig(1.0, 1.0, 2, duration(0.0), duration(0.0), 1L)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KConfig(1.0, 1.0, 2, duration(-1.0), duration(1.0), 1L)
        );
    }

    @Test
    void rejectsUnrepresentableCombinedHorizon() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KConfig(
                        1.0,
                        1.0,
                        2,
                        duration(1_000_000_000_000_000.0),
                        duration(0.001),
                        1L
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KConfig(
                        1.0,
                        1.0,
                        2,
                        duration(Double.MAX_VALUE),
                        duration(Double.MAX_VALUE),
                        1L
                )
        );
    }

    @Test
    void acceptsOverloadedSystem() {
        assertDoesNotThrow(() -> config(2.0, 1.0, 1));
    }

    private static MM1KConfig config(double arrivalRate, double serviceRate, int capacity) {
        return new MM1KConfig(
                arrivalRate,
                serviceRate,
                capacity,
                duration(0.0),
                duration(1.0),
                123L
        );
    }

    private static SimDuration duration(double value) {
        return new SimDuration(value);
    }
}
