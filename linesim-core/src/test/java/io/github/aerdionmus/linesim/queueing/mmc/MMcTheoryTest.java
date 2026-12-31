package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.queueing.mm1.MM1TheoreticalMetrics;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Theory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MMcTheoryTest {

    @Test
    void calculatesCanonicalThreeServerExample() {
        MMcTheoreticalMetrics metrics = MMcTheory.calculate(2.0, 1.0, 3);

        assertEquals(2.0 / 3.0, metrics.utilization(), 1.0e-12);
        assertEquals(26.0 / 9.0, metrics.averageNumberInSystem(), 1.0e-12);
        assertEquals(8.0 / 9.0, metrics.averageQueueLength(), 1.0e-12);
        assertEquals(13.0 / 9.0, metrics.averageTimeInSystem().value(), 1.0e-12);
        assertEquals(4.0 / 9.0, metrics.averageWaitingTime().value(), 1.0e-12);
        assertEquals(2.0, metrics.throughput(), 1.0e-12);
        assertEquals(4.0 / 9.0, metrics.probabilityOfWaiting(), 1.0e-12);
    }

    @Test
    void oneServerMatchesMm1Theory() {
        double arrivalRate = 0.7;
        double serviceRate = 1.0;
        MMcTheoreticalMetrics mmc = MMcTheory.calculate(arrivalRate, serviceRate, 1);
        MM1TheoreticalMetrics mm1 = MM1Theory.calculate(arrivalRate, serviceRate);

        assertEquals(mm1.utilization(), mmc.utilization(), 1.0e-12);
        assertEquals(mm1.averageNumberInSystem(), mmc.averageNumberInSystem(), 1.0e-12);
        assertEquals(mm1.averageQueueLength(), mmc.averageQueueLength(), 1.0e-12);
        assertEquals(
                mm1.averageTimeInSystem().value(),
                mmc.averageTimeInSystem().value(),
                1.0e-12
        );
        assertEquals(
                mm1.averageWaitingTime().value(),
                mmc.averageWaitingTime().value(),
                1.0e-12
        );
        assertEquals(mm1.throughput(), mmc.throughput(), 1.0e-12);
        assertEquals(mm1.utilization(), mmc.probabilityOfWaiting(), 1.0e-12);
    }

    @Test
    void rejectsUnstableSystems() {
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(3.0, 1.0, 3));
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(3.0, 1.0, 2));
    }

    @Test
    void rejectsInvalidRatesAndServerCounts() {
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(0.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(-1.0, 1.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(Double.NaN, 1.0, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> MMcTheory.calculate(Double.POSITIVE_INFINITY, 1.0, 1)
        );
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(1.0, 0.0, 1));
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(1.0, -1.0, 1));
        assertThrows(
                IllegalArgumentException.class,
                () -> MMcTheory.calculate(1.0, Double.NaN, 1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> MMcTheory.calculate(1.0, Double.NEGATIVE_INFINITY, 1)
        );
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(1.0, 2.0, 0));
        assertThrows(IllegalArgumentException.class, () -> MMcTheory.calculate(1.0, 2.0, -1));
    }

    @Test
    void ordinaryStableResultsAreFiniteAndProbabilityIsBounded() {
        MMcTheoreticalMetrics metrics = MMcTheory.calculate(9.0, 1.0, 10);

        assertTrue(Double.isFinite(metrics.utilization()));
        assertTrue(Double.isFinite(metrics.averageNumberInSystem()));
        assertTrue(Double.isFinite(metrics.averageQueueLength()));
        assertTrue(Double.isFinite(metrics.averageTimeInSystem().value()));
        assertTrue(Double.isFinite(metrics.averageWaitingTime().value()));
        assertTrue(Double.isFinite(metrics.throughput()));
        assertTrue(metrics.utilization() > 0.0 && metrics.utilization() < 1.0);
        assertTrue(
                metrics.probabilityOfWaiting() >= 0.0
                        && metrics.probabilityOfWaiting() <= 1.0
        );
    }

    @Test
    void rejectsTheoreticalMetricsThatCannotBeRepresented() {
        assertThrows(
                IllegalArgumentException.class,
                () -> MMcTheory.calculate(Double.MIN_VALUE, 2.0 * Double.MIN_VALUE, 1)
        );
    }

    @Test
    void theoreticalMetricsRecordValidatesItsValues() {
        SimDuration time = new SimDuration(1.0);

        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcTheoreticalMetrics(0.0, 1.0, 0.0, time, time, 1.0, 0.5)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcTheoreticalMetrics(0.5, Double.NaN, 0.0, time, time, 1.0, 0.5)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcTheoreticalMetrics(0.5, 1.0, 0.0, time, time, 1.0, 1.1)
        );
        assertThrows(
                NullPointerException.class,
                () -> new MMcTheoreticalMetrics(0.5, 1.0, 0.0, null, time, 1.0, 0.5)
        );
    }
}
