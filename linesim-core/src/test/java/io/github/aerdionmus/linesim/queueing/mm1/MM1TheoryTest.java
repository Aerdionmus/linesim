package io.github.aerdionmus.linesim.queueing.mm1;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MM1TheoryTest {

    @Test
    void calculatesSpecifiedStableConfiguration() {
        MM1TheoreticalMetrics metrics = MM1Theory.calculate(0.7, 1.0);

        assertEquals(0.7, metrics.utilization(), 1.0e-10);
        assertEquals(2.3333333333, metrics.averageNumberInSystem(), 1.0e-9);
        assertEquals(1.6333333333, metrics.averageQueueLength(), 1.0e-9);
        assertEquals(3.3333333333, metrics.averageTimeInSystem().value(), 1.0e-9);
        assertEquals(2.3333333333, metrics.averageWaitingTime().value(), 1.0e-9);
        assertEquals(0.7, metrics.throughput(), 1.0e-10);
    }

    @Test
    void calculatesAnotherKnownStableConfiguration() {
        MM1TheoreticalMetrics metrics = MM1Theory.calculate(1.0, 3.0);

        assertEquals(1.0 / 3.0, metrics.utilization(), 1.0e-12);
        assertEquals(0.5, metrics.averageNumberInSystem(), 1.0e-12);
        assertEquals(1.0 / 6.0, metrics.averageQueueLength(), 1.0e-12);
        assertEquals(0.5, metrics.averageTimeInSystem().value(), 1.0e-12);
        assertEquals(1.0 / 6.0, metrics.averageWaitingTime().value(), 1.0e-12);
        assertEquals(1.0, metrics.throughput(), 1.0e-12);
    }

    @Test
    void rejectsUnstableRates() {
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(2.0, 1.0));
    }

    @Test
    void rejectsInvalidRates() {
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(-1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> MM1Theory.calculate(1.0, -1.0));
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1Theory.calculate(Double.NaN, 1.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1Theory.calculate(Double.POSITIVE_INFINITY, 1.0)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1Theory.calculate(1.0, Double.POSITIVE_INFINITY)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1Theory.calculate(1.0, Double.NEGATIVE_INFINITY)
        );
    }

    @Test
    void rejectsUnrepresentableTheoreticalResults() {
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1Theory.calculate(Double.MIN_VALUE, 2.0 * Double.MIN_VALUE)
        );
    }
}
