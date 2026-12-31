package io.github.aerdionmus.linesim.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimTimeTest {

    @Test
    void acceptsZeroAndNormalizesNegativeZero() {
        assertEquals(SimTime.ZERO, new SimTime(0.0));

        SimTime negativeZero = new SimTime(-0.0);
        assertEquals(
                Double.doubleToRawLongBits(0.0),
                Double.doubleToRawLongBits(negativeZero.value())
        );
    }

    @Test
    void rejectsNegativeAndNonFiniteValues() {
        assertThrows(IllegalArgumentException.class, () -> new SimTime(-1.0));
        assertThrows(IllegalArgumentException.class, () -> new SimTime(Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimTime(Double.POSITIVE_INFINITY)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimTime(Double.NEGATIVE_INFINITY)
        );
    }

    @Test
    void addsDurationAndComparesNumerically() {
        SimTime time = new SimTime(2.5);

        assertEquals(new SimTime(5.0), time.plus(new SimDuration(2.5)));
        assertTrue(new SimTime(2.0).compareTo(new SimTime(3.0)) < 0);
    }

    @Test
    void rejectsAdditionThatOverflows() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimTime(Double.MAX_VALUE).plus(new SimDuration(Double.MAX_VALUE))
        );
    }

    @Test
    void rejectsPositiveDurationThatCannotAdvanceLargeTimestamp() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new SimTime(1_000_000_000_000_000.0)
                        .plus(new SimDuration(0.001))
        );

        assertTrue(exception.getMessage().contains("too small to advance"));
    }

    @Test
    void rejectsNullDuration() {
        assertThrows(NullPointerException.class, () -> SimTime.ZERO.plus(null));
    }
}
