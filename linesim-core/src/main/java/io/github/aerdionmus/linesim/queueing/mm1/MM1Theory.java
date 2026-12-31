package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;

/**
 * Calculates stationary analytical metrics for stable M/M/1 queues.
 */
public final class MM1Theory {

    private MM1Theory() {
    }

    /**
     * Calculates the stationary M/M/1 metrics.
     *
     * @param arrivalRate arrival rate in inverse simulation-time units
     * @param serviceRate service rate in inverse simulation-time units
     * @return the analytical metrics
     * @throws IllegalArgumentException if a rate is invalid, the queue is unstable, or a
     *     metric cannot be represented as a finite positive value
     */
    public static MM1TheoreticalMetrics calculate(double arrivalRate, double serviceRate) {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
        if (arrivalRate >= serviceRate) {
            throw new IllegalArgumentException(
                    "Stationary M/M/1 metrics require arrivalRate < serviceRate"
            );
        }

        double rateDifference = serviceRate - arrivalRate;
        double utilization = arrivalRate / serviceRate;
        double averageNumberInSystem = arrivalRate / rateDifference;
        double averageQueueLength = utilization * averageNumberInSystem;
        double averageTimeInSystem = 1.0 / rateDifference;
        double averageWaitingTime = utilization * averageTimeInSystem;

        requirePositiveFiniteMetric(utilization, "utilization");
        requirePositiveFiniteMetric(averageNumberInSystem, "averageNumberInSystem");
        requirePositiveFiniteMetric(averageQueueLength, "averageQueueLength");
        requirePositiveFiniteMetric(averageTimeInSystem, "averageTimeInSystem");
        requirePositiveFiniteMetric(averageWaitingTime, "averageWaitingTime");
        requirePositiveFiniteMetric(arrivalRate, "throughput");

        return new MM1TheoreticalMetrics(
                utilization,
                averageNumberInSystem,
                averageQueueLength,
                new SimDuration(averageTimeInSystem),
                new SimDuration(averageWaitingTime),
                arrivalRate
        );
    }

    private static void requirePositiveFiniteRate(double rate, String name) {
        if (!Double.isFinite(rate) || rate <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }

    private static void requirePositiveFiniteMetric(double metric, String name) {
        if (!Double.isFinite(metric) || metric <= 0.0) {
            throw new IllegalArgumentException(
                    "Theoretical " + name + " cannot be represented as a finite positive value"
            );
        }
    }
}
