package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MM1KTheoryTest {

    @Test
    void calculatesOverloadedCapacityTwoQueue() {
        MM1KTheoreticalMetrics metrics = MM1KTheory.calculate(2.0, 1.0, 2);

        assertEquals(4.0 / 7.0, metrics.blockingProbability(), 1.0e-12);
        assertEquals(6.0 / 7.0, metrics.throughput(), 1.0e-12);
        assertEquals(6.0 / 7.0, metrics.utilization(), 1.0e-12);
        assertEquals(10.0 / 7.0, metrics.averageNumberInSystem(), 1.0e-12);
        assertEquals(4.0 / 7.0, metrics.averageQueueLength(), 1.0e-12);
        assertEquals(5.0 / 3.0, metrics.averageTimeInSystem().value(), 1.0e-12);
        assertEquals(2.0 / 3.0, metrics.averageWaitingTime().value(), 1.0e-12);
    }

    @Test
    void calculatesEqualRateCapacityOneQueue() {
        MM1KTheoreticalMetrics metrics = MM1KTheory.calculate(1.0, 1.0, 1);

        assertEquals(0.5, metrics.blockingProbability(), 1.0e-12);
        assertEquals(0.5, metrics.throughput(), 1.0e-12);
        assertEquals(0.5, metrics.utilization(), 1.0e-12);
        assertEquals(0.5, metrics.averageNumberInSystem(), 1.0e-12);
        assertEquals(0.0, metrics.averageQueueLength(), 0.0);
        assertEquals(1.0, metrics.averageTimeInSystem().value(), 1.0e-12);
        assertEquals(0.0, metrics.averageWaitingTime().value(), 0.0);
    }

    @Test
    void calculatesUnderloadedCapacityThreeQueue() {
        MM1KTheoreticalMetrics metrics = MM1KTheory.calculate(0.5, 1.0, 3);

        assertEquals(1.0 / 15.0, metrics.blockingProbability(), 1.0e-12);
        assertEquals(7.0 / 15.0, metrics.throughput(), 1.0e-12);
        assertEquals(7.0 / 15.0, metrics.utilization(), 1.0e-12);
        assertEquals(11.0 / 15.0, metrics.averageNumberInSystem(), 1.0e-12);
        assertEquals(4.0 / 15.0, metrics.averageQueueLength(), 1.0e-12);
        assertEquals(11.0 / 7.0, metrics.averageTimeInSystem().value(), 1.0e-12);
        assertEquals(4.0 / 7.0, metrics.averageWaitingTime().value(), 1.0e-12);
    }

    @Test
    void handlesRhoImmediatelyBelowAndAboveOne() {
        MM1KTheoreticalMetrics below = MM1KTheory.calculate(Math.nextDown(1.0), 1.0, 3);
        MM1KTheoreticalMetrics above = MM1KTheory.calculate(Math.nextUp(1.0), 1.0, 3);

        assertFiniteAndBounded(below);
        assertFiniteAndBounded(above);
        assertEquals(1.5, below.averageNumberInSystem(), 1.0e-12);
        assertEquals(1.5, above.averageNumberInSystem(), 1.0e-12);
    }

    @Test
    void handlesVeryLargeAndVerySmallRateRatios() {
        MM1KTheoreticalMetrics overloaded = MM1KTheory.calculate(1.0e200, 1.0e-200, 3);
        MM1KTheoreticalMetrics underloaded = MM1KTheory.calculate(1.0e-200, 1.0e200, 3);

        assertFiniteAndBounded(overloaded);
        assertEquals(1.0, overloaded.blockingProbability(), 0.0);
        assertEquals(1.0e-200, overloaded.throughput(), 1.0e-212);
        assertEquals(1.0, overloaded.utilization(), 0.0);
        assertEquals(3.0, overloaded.averageNumberInSystem(), 1.0e-12);

        assertFiniteAndBounded(underloaded);
        assertEquals(0.0, underloaded.blockingProbability(), 0.0);
        assertEquals(1.0e-200, underloaded.throughput(), 1.0e-212);
        assertEquals(1.0e-200, underloaded.averageTimeInSystem().value(), 1.0e-212);
    }

    @Test
    void calculatesIntegerMaximumCapacityWithoutCapacityProportionalIteration() {
        MM1KTheoreticalMetrics metrics = MM1KTheory.calculate(1.0, 1.0, Integer.MAX_VALUE);

        assertFiniteAndBounded(metrics);
        assertEquals(1.0 / ((double) Integer.MAX_VALUE + 1.0),
                metrics.blockingProbability(), 1.0e-20);
        assertEquals(Integer.MAX_VALUE / 2.0, metrics.averageNumberInSystem(), 0.0);
    }

    @Test
    void rejectsInvalidRatesAndCapacity() {
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(0.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(-1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(Double.NaN, 1.0, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1KTheory.calculate(Double.POSITIVE_INFINITY, 1.0, 1)
        );
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(1.0, 0.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(1.0, -1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(1.0, Double.NaN, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> MM1KTheory.calculate(1.0, Double.NEGATIVE_INFINITY, 1)
        );
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(1.0, 1.0, 0));
        assertThrows(IllegalArgumentException.class, () -> MM1KTheory.calculate(1.0, 1.0, -1));
    }

    @Test
    void theoreticalMetricsAreFiniteAndProbabilitiesAreBounded() {
        assertFiniteAndBounded(MM1KTheory.calculate(1.0, 1.0, 1));
        assertFiniteAndBounded(MM1KTheory.calculate(2.0, 1.0, 3));
        assertFiniteAndBounded(MM1KTheory.calculate(0.5, 1.0, 10));
    }

    @Test
    void metricsRecordRejectsInvalidValues() {
        SimDuration time = new SimDuration(1.0);

        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KTheoreticalMetrics(-0.1, 1.0, 0.5, 1.0, 0.0, time, time)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 0.0, 0.5, 1.0, 0.0, time, time)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 1.0, 1.1, 1.0, 0.0, time, time)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 1.0, 0.5, -1.0, 0.0, time, time)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 1.0, 0.5, 1.0, Double.NaN, time, time)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 1.0, 0.5, 1.0, 0.0, null, time)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MM1KTheoreticalMetrics(0.1, 1.0, 0.5, 1.0, 0.0, time, null)
        );
    }

    private static void assertFiniteAndBounded(MM1KTheoreticalMetrics metrics) {
        assertTrue(Double.isFinite(metrics.blockingProbability()));
        assertTrue(metrics.blockingProbability() >= 0.0 && metrics.blockingProbability() <= 1.0);
        assertTrue(Double.isFinite(metrics.throughput()) && metrics.throughput() > 0.0);
        assertTrue(Double.isFinite(metrics.utilization()));
        assertTrue(metrics.utilization() >= 0.0 && metrics.utilization() <= 1.0);
        assertTrue(Double.isFinite(metrics.averageNumberInSystem()));
        assertTrue(metrics.averageNumberInSystem() >= 0.0);
        assertTrue(Double.isFinite(metrics.averageQueueLength()));
        assertTrue(metrics.averageQueueLength() >= 0.0);
        assertTrue(Double.isFinite(metrics.averageTimeInSystem().value()));
        assertTrue(metrics.averageTimeInSystem().value() >= 0.0);
        assertTrue(Double.isFinite(metrics.averageWaitingTime().value()));
        assertTrue(metrics.averageWaitingTime().value() >= 0.0);
    }
}
