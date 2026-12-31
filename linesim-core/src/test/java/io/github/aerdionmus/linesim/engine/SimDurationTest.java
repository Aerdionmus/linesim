package io.github.aerdionmus.linesim.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SimDurationTest {

    @Test
    void acceptsZeroAndNormalizesNegativeZero() {
        assertEquals(SimDuration.ZERO, new SimDuration(0.0));

        SimDuration negativeZero = new SimDuration(-0.0);
        assertEquals(
                Double.doubleToRawLongBits(0.0),
                Double.doubleToRawLongBits(negativeZero.value())
        );
    }

    @Test
    void rejectsNegativeAndNonFiniteValues() {
        assertThrows(IllegalArgumentException.class, () -> new SimDuration(-1.0));
        assertThrows(IllegalArgumentException.class, () -> new SimDuration(Double.NaN));
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimDuration(Double.POSITIVE_INFINITY)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new SimDuration(Double.NEGATIVE_INFINITY)
        );
    }
}
