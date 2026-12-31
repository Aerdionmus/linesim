package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;

/**
 * Calculates stationary analytical metrics for stable M/M/c queues.
 */
public final class MMcTheory {

    private MMcTheory() {
    }

    /**
     * Calculates stationary M/M/c metrics for a shared unlimited FIFO queue.
     *
     * @param arrivalRate Poisson arrival rate in inverse simulation-time units
     * @param serviceRate exponential service rate per server in inverse simulation-time units
     * @param serverCount number of identical parallel servers
     * @return the stationary analytical metrics
     * @throws IllegalArgumentException if a rate or server count is invalid, the queue is
     *     unstable, or a theoretical metric is not representable
     */
    public static MMcTheoreticalMetrics calculate(
            double arrivalRate,
            double serviceRate,
            int serverCount
    ) {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
        if (serverCount <= 0) {
            throw new IllegalArgumentException("serverCount must be positive");
        }

        double offeredTraffic = arrivalRate / serviceRate;
        if (!Double.isFinite(offeredTraffic) || offeredTraffic <= 0.0) {
            throw new IllegalArgumentException(
                    "Offered traffic is not representable as a finite positive value"
            );
        }
        double utilization = offeredTraffic / serverCount;
        if (!Double.isFinite(utilization) || utilization <= 0.0 || utilization >= 1.0) {
            throw new IllegalArgumentException(
                    "Stationary M/M/c metrics require arrivalRate < serverCount * serviceRate "
                            + "and representable utilization"
            );
        }

        double blockingProbability = 1.0;
        for (long n = 1; ; n++) {
            double numerator = offeredTraffic * blockingProbability;
            double nextBlockingProbability = numerator / (n + numerator);
            if (!Double.isFinite(nextBlockingProbability) || nextBlockingProbability <= 0.0) {
                throw new IllegalArgumentException(
                        "Erlang B probability is not representable as a positive finite value"
                );
            }
            blockingProbability = nextBlockingProbability;
            if (n == serverCount) {
                break;
            }
        }

        double probabilityDenominator = (1.0 - utilization)
                + utilization * blockingProbability;
        double probabilityOfWaiting = blockingProbability / probabilityDenominator;
        if (!Double.isFinite(probabilityOfWaiting)
                || probabilityOfWaiting <= 0.0
                || probabilityOfWaiting > 1.0) {
            throw new IllegalArgumentException(
                    "Erlang C probability is not representable within [0, 1]"
            );
        }

        double meanServiceTime = 1.0 / serviceRate;
        requirePositiveFiniteMetric(meanServiceTime, "mean service time");

        double logAverageWaitingTime = Math.log(probabilityOfWaiting)
                - Math.log(serverCount)
                - Math.log(serviceRate)
                - Math.log1p(-utilization);
        double averageWaitingTime = Math.exp(logAverageWaitingTime);
        requirePositiveFiniteMetric(averageWaitingTime, "average waiting time");

        double averageTimeInSystem = averageWaitingTime + meanServiceTime;
        double averageQueueLength = arrivalRate * averageWaitingTime;
        double averageNumberInSystem = arrivalRate * averageTimeInSystem;
        requirePositiveFiniteMetric(averageTimeInSystem, "average time in system");
        requirePositiveFiniteMetric(averageQueueLength, "average queue length");
        requirePositiveFiniteMetric(averageNumberInSystem, "average number in system");

        return new MMcTheoreticalMetrics(
                utilization,
                averageNumberInSystem,
                averageQueueLength,
                new SimDuration(averageTimeInSystem),
                new SimDuration(averageWaitingTime),
                arrivalRate,
                probabilityOfWaiting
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
                    name + " is not representable as a finite positive value"
            );
        }
    }
}
