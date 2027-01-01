package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MMcStatisticalValidationTest {

    private static final double ARRIVAL_RATE = 2.0;
    private static final double SERVICE_RATE = 1.0;
    private static final int SERVER_COUNT = 3;
    private static final int REPLICATION_COUNT = 30;
    private static final double T_CRITICAL = 3.10;
    private static final long BASE_SEED = 0x4D4D_3341_0000L;
    private static final double WARM_UP_DURATION = 10_000.0;
    private static final double MEASUREMENT_DURATION = 100_000.0;

    @Test
    void replicationConfidenceIntervalsContainErlangCTheoryAndLittleLawZero() {
        List<ReplicationMeasurements> replications = new ArrayList<>(REPLICATION_COUNT);
        MMcTheoreticalMetrics theoretical = MMcTheory.calculate(
                ARRIVAL_RATE,
                SERVICE_RATE,
                SERVER_COUNT
        );

        for (int replication = 0; replication < REPLICATION_COUNT; replication++) {
            int replicationNumber = replication;
            long seed = BASE_SEED + replication;
            MMcConfig config = new MMcConfig(
                    ARRIVAL_RATE,
                    SERVICE_RATE,
                    SERVER_COUNT,
                    new SimDuration(WARM_UP_DURATION),
                    new SimDuration(MEASUREMENT_DURATION),
                    seed
            );
            MMcResult result = new MMcSimulator(config).run();

            assertTrue(
                    result.averageTimeInSystem().isPresent(),
                    "Replication " + replicationNumber + " has no average time in system"
            );
            assertTrue(
                    result.averageWaitingTime().isPresent(),
                    "Replication " + replicationNumber + " has no average waiting time"
            );
            assertTrue(
                    result.probabilityOfWaiting().isPresent(),
                    "Replication " + replicationNumber + " has no probability of waiting"
            );
            double averageTimeInSystem = result.averageTimeInSystem()
                    .orElseThrow()
                    .value();
            double averageWaitingTime = result.averageWaitingTime()
                    .orElseThrow()
                    .value();

            replications.add(new ReplicationMeasurements(
                    result.throughput(),
                    result.utilization(),
                    result.averageNumberInSystem(),
                    result.averageQueueLength(),
                    averageTimeInSystem,
                    averageWaitingTime,
                    result.probabilityOfWaiting().orElseThrow(),
                    result.averageNumberInSystem()
                            - ARRIVAL_RATE * averageTimeInSystem,
                    result.averageQueueLength()
                            - ARRIVAL_RATE * averageWaitingTime
            ));
        }

        assertTargetInInterval(
                "throughput",
                theoretical.throughput(),
                summarize(replications, ReplicationMeasurements::throughput)
        );
        assertTargetInInterval(
                "utilization",
                theoretical.utilization(),
                summarize(replications, ReplicationMeasurements::utilization)
        );
        assertTargetInInterval(
                "average number in system (L)",
                theoretical.averageNumberInSystem(),
                summarize(replications, ReplicationMeasurements::averageNumberInSystem)
        );
        assertTargetInInterval(
                "average queue length (Lq)",
                theoretical.averageQueueLength(),
                summarize(replications, ReplicationMeasurements::averageQueueLength)
        );
        assertTargetInInterval(
                "average time in system (W)",
                theoretical.averageTimeInSystem().value(),
                summarize(replications, ReplicationMeasurements::averageTimeInSystem)
        );
        assertTargetInInterval(
                "average waiting time (Wq)",
                theoretical.averageWaitingTime().value(),
                summarize(replications, ReplicationMeasurements::averageWaitingTime)
        );
        assertTargetInInterval(
                "probability of waiting",
                theoretical.probabilityOfWaiting(),
                summarize(replications, ReplicationMeasurements::probabilityOfWaiting)
        );
        assertTargetInInterval(
                "Little's Law system residual",
                0.0,
                summarize(replications, ReplicationMeasurements::systemResidual)
        );
        assertTargetInInterval(
                "Little's Law queue residual",
                0.0,
                summarize(replications, ReplicationMeasurements::queueResidual)
        );
    }

    private static ConfidenceInterval summarize(
            List<ReplicationMeasurements> replications,
            ToDoubleFunction<ReplicationMeasurements> metric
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
        String diagnostic = String.format(
                Locale.ROOT,
                "%s: mean=%.10f, sample SD=%.10f, SE=%.10f, "
                        + "99.5%% CI=[%.10f, %.10f], target=%.10f",
                metric,
                interval.mean(),
                interval.sampleStandardDeviation(),
                interval.standardError(),
                interval.lowerBound(),
                interval.upperBound(),
                target
        );
        System.out.println(diagnostic);
        assertTrue(
                target >= interval.lowerBound() && target <= interval.upperBound(),
                diagnostic
        );
    }

    private record ReplicationMeasurements(
            double throughput,
            double utilization,
            double averageNumberInSystem,
            double averageQueueLength,
            double averageTimeInSystem,
            double averageWaitingTime,
            double probabilityOfWaiting,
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
