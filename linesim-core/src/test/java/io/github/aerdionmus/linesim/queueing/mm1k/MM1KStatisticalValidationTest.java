package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MM1KStatisticalValidationTest {

    private static final double ARRIVAL_RATE = 2.0;
    private static final double SERVICE_RATE = 1.0;
    private static final int SYSTEM_CAPACITY = 3;
    private static final int REPLICATION_COUNT = 30;
    private static final double T_CRITICAL = 3.10;
    private static final long BASE_SEED = 0x4D4D_314B_0000L;
    private static final double WARM_UP_DURATION = 10_000.0;
    private static final double MEASUREMENT_DURATION = 100_000.0;
    private static final double THEORY_TOLERANCE = 1.0e-10;

    @Test
    void replicationIntervalsContainTheoryAndLittleLawResidualZero() {
        MM1KTheoreticalMetrics theoretical = MM1KTheory.calculate(
                ARRIVAL_RATE,
                SERVICE_RATE,
                SYSTEM_CAPACITY
        );
        assertTheoryMatchesReference(theoretical);

        List<ReplicationMeasurement> replications = new ArrayList<>(REPLICATION_COUNT);
        for (int replication = 0; replication < REPLICATION_COUNT; replication++) {
            int replicationNumber = replication + 1;
            long seed = BASE_SEED + replication;
            MM1KConfig config = new MM1KConfig(
                    ARRIVAL_RATE,
                    SERVICE_RATE,
                    SYSTEM_CAPACITY,
                    new SimDuration(WARM_UP_DURATION),
                    new SimDuration(MEASUREMENT_DURATION),
                    seed
            );
            MM1KResult result = new MM1KSimulator(config).run();

            double blockingProbability = requirePresent(
                    result.blockingProbability(),
                    replicationNumber,
                    "blocking probability"
            );
            double averageWaitingTime = requirePresent(
                    result.averageWaitingTime(),
                    replicationNumber,
                    "average waiting time"
            );
            double averageTimeInSystem = requirePresent(
                    result.averageTimeInSystem(),
                    replicationNumber,
                    "average time in system"
            );

            replications.add(new ReplicationMeasurement(
                    blockingProbability,
                    result.throughput(),
                    result.utilization(),
                    result.averageNumberInSystem(),
                    result.averageQueueLength(),
                    averageWaitingTime,
                    averageTimeInSystem,
                    result.averageNumberInSystem()
                            - result.throughput() * averageTimeInSystem,
                    result.averageQueueLength()
                            - result.throughput() * averageWaitingTime
            ));
        }
        assertEquals(REPLICATION_COUNT, replications.size());

        System.out.println(
                "M/M/1/K statistical validation: replications="
                        + REPLICATION_COUNT
                        + ", interval checks=9, seed policy=BASE_SEED + replication index"
        );
        assertTargetInInterval(
                "blocking probability",
                theoretical.blockingProbability(),
                summarize(replications, ReplicationMeasurement::blockingProbability)
        );
        assertTargetInInterval(
                "effective throughput",
                theoretical.throughput(),
                summarize(replications, ReplicationMeasurement::throughput)
        );
        assertTargetInInterval(
                "server utilization",
                theoretical.utilization(),
                summarize(replications, ReplicationMeasurement::utilization)
        );
        assertTargetInInterval(
                "average number in system (L)",
                theoretical.averageNumberInSystem(),
                summarize(replications, ReplicationMeasurement::averageNumberInSystem)
        );
        assertTargetInInterval(
                "average queue length (Lq)",
                theoretical.averageQueueLength(),
                summarize(replications, ReplicationMeasurement::averageQueueLength)
        );
        assertTargetInInterval(
                "average waiting time (Wq)",
                theoretical.averageWaitingTime().value(),
                summarize(replications, ReplicationMeasurement::averageWaitingTime)
        );
        assertTargetInInterval(
                "average time in system (W)",
                theoretical.averageTimeInSystem().value(),
                summarize(replications, ReplicationMeasurement::averageTimeInSystem)
        );
        assertTargetInInterval(
                "Little's Law system residual",
                0.0,
                summarize(replications, ReplicationMeasurement::systemResidual)
        );
        assertTargetInInterval(
                "Little's Law queue residual",
                0.0,
                summarize(replications, ReplicationMeasurement::queueResidual)
        );
    }

    private static void assertTheoryMatchesReference(MM1KTheoreticalMetrics theoretical) {
        assertEquals(8.0 / 15.0, theoretical.blockingProbability(), THEORY_TOLERANCE);
        assertEquals(14.0 / 15.0, theoretical.throughput(), THEORY_TOLERANCE);
        assertEquals(14.0 / 15.0, theoretical.utilization(), THEORY_TOLERANCE);
        assertEquals(34.0 / 15.0, theoretical.averageNumberInSystem(), THEORY_TOLERANCE);
        assertEquals(4.0 / 3.0, theoretical.averageQueueLength(), THEORY_TOLERANCE);
        assertEquals(17.0 / 7.0, theoretical.averageTimeInSystem().value(), THEORY_TOLERANCE);
        assertEquals(10.0 / 7.0, theoretical.averageWaitingTime().value(), THEORY_TOLERANCE);
    }

    private static double requirePresent(
            OptionalDouble metric,
            int replicationNumber,
            String metricName
    ) {
        assertTrue(
                metric.isPresent(),
                "Replication " + replicationNumber + " has no " + metricName
        );
        return metric.orElseThrow();
    }

    private static ConfidenceInterval summarize(
            List<ReplicationMeasurement> replications,
            ToDoubleFunction<ReplicationMeasurement> metric
    ) {
        double mean = replications.stream().mapToDouble(metric).average().orElseThrow();
        double squaredDeviationSum = replications.stream()
                .mapToDouble(measurement -> {
                    double deviation = metric.applyAsDouble(measurement) - mean;
                    return deviation * deviation;
                })
                .sum();
        double sampleStandardDeviation = Math.sqrt(
                squaredDeviationSum / (replications.size() - 1)
        );
        double standardError = sampleStandardDeviation / Math.sqrt(replications.size());
        double margin = T_CRITICAL * standardError;

        return new ConfidenceInterval(
                mean,
                sampleStandardDeviation,
                standardError,
                mean - margin,
                mean + margin
        );
    }

    private static void assertTargetInInterval(
            String metric,
            double target,
            ConfidenceInterval interval
    ) {
        boolean containsTarget = target >= interval.lowerBound()
                && target <= interval.upperBound();
        String diagnostic = String.format(
                Locale.ROOT,
                "%s: mean=%.10f, sample SD=%.10f, SE=%.10f, "
                        + "99.5%% CI=[%.10f, %.10f], target=%.10f, %s",
                metric,
                interval.mean(),
                interval.sampleStandardDeviation(),
                interval.standardError(),
                interval.lowerBound(),
                interval.upperBound(),
                target,
                containsTarget ? "PASS" : "FAIL"
        );
        System.out.println(diagnostic);
        assertTrue(containsTarget, diagnostic);
    }

    private record ReplicationMeasurement(
            double blockingProbability,
            double throughput,
            double utilization,
            double averageNumberInSystem,
            double averageQueueLength,
            double averageWaitingTime,
            double averageTimeInSystem,
            double systemResidual,
            double queueResidual
    ) {
    }

    private record ConfidenceInterval(
            double mean,
            double sampleStandardDeviation,
            double standardError,
            double lowerBound,
            double upperBound
    ) {
    }
}
