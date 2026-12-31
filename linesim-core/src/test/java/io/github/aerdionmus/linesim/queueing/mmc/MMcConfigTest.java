package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MMcConfigTest {

    @Test
    void acceptsValidAndOverloadedFiniteHorizonConfigurations() {
        MMcConfig valid = config(2.0, 1.0, 3);
        MMcConfig overloaded = config(3.0, 1.0, 2);

        assertEquals(3, valid.serverCount());
        assertEquals(3.0, overloaded.arrivalRate());
    }

    @Test
    void rejectsInvalidArrivalRates() {
        assertThrows(IllegalArgumentException.class, () -> config(0.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> config(-1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> config(Double.NaN, 1.0, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.POSITIVE_INFINITY, 1.0, 1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(Double.NEGATIVE_INFINITY, 1.0, 1)
        );
    }

    @Test
    void rejectsInvalidServiceRates() {
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 0.0, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, -1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, Double.NaN, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.POSITIVE_INFINITY, 1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> config(1.0, Double.NEGATIVE_INFINITY, 1)
        );
    }

    @Test
    void rejectsNonpositiveServerCount() {
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 2.0, 0));
        assertThrows(IllegalArgumentException.class, () -> config(1.0, 2.0, -1));
    }

    @Test
    void rejectsNullDurations() {
        assertThrows(
                NullPointerException.class,
                () -> new MMcConfig(1.0, 2.0, 1, null, duration(1.0), 1L)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MMcConfig(1.0, 2.0, 1, duration(0.0), null, 1L)
        );
    }

    @Test
    void rejectsZeroMeasurementAndNegativeWarmUpDurations() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcConfig(1.0, 2.0, 1, duration(0.0), duration(0.0), 1L)
        );
        assertThrows(IllegalArgumentException.class, () -> duration(-1.0));
    }

    @Test
    void rejectsUnrepresentableCombinedHorizon() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcConfig(
                        1.0,
                        2.0,
                        2,
                        duration(1_000_000_000_000_000.0),
                        duration(0.001),
                        1L
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcConfig(
                        1.0,
                        2.0,
                        2,
                        duration(Double.MAX_VALUE),
                        duration(Double.MAX_VALUE),
                        1L
                )
        );
    }

    private static MMcConfig config(double arrivalRate, double serviceRate, int serverCount) {
        return new MMcConfig(
                arrivalRate,
                serviceRate,
                serverCount,
                duration(0.0),
                duration(1.0),
                123L
        );
    }

    private static SimDuration duration(double value) {
        return new SimDuration(value);
    }
}
