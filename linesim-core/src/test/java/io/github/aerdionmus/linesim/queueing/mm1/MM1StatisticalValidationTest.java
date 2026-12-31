package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MM1StatisticalValidationTest {

    private static final double ARRIVAL_RATE = 0.7;
    private static final double SERVICE_RATE = 1.0;
    private static final int REPLICATION_COUNT = 30;
    private static final double T_CRITICAL = 3.10;
    private static final long BASE_SEED = 0x4D4D_3243_0000L;

    @Test
    void replicationConfidenceIntervalsContainTheoryAndLittleLawResidualZero() {
        List<ReplicationMeasurements> replications = new ArrayList<>(REPLICATION_COUNT);
        MM1TheoreticalMetrics theoretical = MM1Theory.calculate(
                ARRIVAL_RATE,
                SERVICE_RATE
        );

        for (int replication = 0; replication < REPLICATION_COUNT; replication++) {
            int replicationNumber = replication;
            long seed = BASE_SEED + replication;
            MM1Config config = new MM1Config(
                    ARRIVAL_RATE,
                    SERVICE_RATE,
                    new SimDuration(10_000.0),
                    new SimDuration(100_000.0),
                    seed
            );
            MM1Result result = new MM1Simulator(config).run();
            SimDuration averageTimeInSystem = result.averageTimeInSystem()
                    .orElseThrow(() -> new AssertionError(
                            "Replication " + replicationNumber
                                    + " has no average time in system"
                    ));
            SimDuration averageWaitingTime = result.averageWaitingTime()
                    .orElseThrow(() -> new AssertionError(
                            "Replication " + replicationNumber
                                    + " has no average waiting time"
                    ));

            replications.add(new ReplicationMeasurements(
                    result.throughput(),
                    result.utilization(),
                    result.averageNumberInSystem(),
                    result.averageQueueLength(),
                    averageTimeInSystem.value(),
                    averageWaitingTime.value(),
                    result.averageNumberInSystem()
                            - ARRIVAL_RATE * averageTimeInSystem.value(),
                    result.averageQueueLength()
                            - ARRIVAL_RATE * averageWaitingTime.value()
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
        double standardDeviation = Math.sqrt(squaredDeviationSum / (replications.size() - 1));
        double standardError = standardDeviation / Math.sqrt(replications.size());
        double margin = T_CRITICAL * standardError;

        return new ConfidenceInterval(
                mean,
                standardDeviation,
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
