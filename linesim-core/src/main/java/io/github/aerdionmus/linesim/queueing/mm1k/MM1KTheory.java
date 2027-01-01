package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;

/**
 * Calculates stationary analytical metrics for finite-capacity M/M/1/K queues.
 */
public final class MM1KTheory {

    private static final double NEAR_ONE_SERIES_LIMIT = 0.1;
    private static final double PROBABILITY_ROUNDOFF_TOLERANCE = 16.0 * Math.ulp(1.0);

    private MM1KTheory() {
    }

    /**
     * Calculates stationary metrics for an M/M/1/K queue.
     *
     * @param arrivalRate Poisson arrival rate in inverse simulation-time units
     * @param serviceRate exponential service rate in inverse simulation-time units
     * @param systemCapacity total system capacity, including the customer in service
     * @return the stationary theoretical metrics
     * @throws IllegalArgumentException if a rate or capacity is invalid, or a metric cannot
     *     be represented as a finite value
     */
    public static MM1KTheoreticalMetrics calculate(
            double arrivalRate,
            double serviceRate,
            int systemCapacity
    ) {
        requirePositiveFiniteRate(arrivalRate, "arrivalRate");
        requirePositiveFiniteRate(serviceRate, "serviceRate");
        if (systemCapacity < 1) {
            throw new IllegalArgumentException("systemCapacity must be at least one");
        }

        long stateCount = (long) systemCapacity + 1L;
        double stateCountAsDouble = stateCount;
        double logRho = logRateRatio(arrivalRate, serviceRate);

        double emptyProbability;
        double blockingProbability;
        if (logRho == 0.0) {
            emptyProbability = 1.0 / stateCountAsDouble;
            blockingProbability = emptyProbability;
        } else if (logRho < 0.0) {
            emptyProbability = -Math.expm1(logRho)
                    / -Math.expm1(stateCountAsDouble * logRho);
            blockingProbability = emptyProbability
                    * Math.exp((double) systemCapacity * logRho);
        } else {
            // Reciprocal geometric sums avoid forming powers of an overloaded rho.
            double logEmptyProbability = Math.log(-Math.expm1(-logRho))
                    - (double) systemCapacity * logRho
                    - Math.log(-Math.expm1(-stateCountAsDouble * logRho));
            emptyProbability = Math.exp(logEmptyProbability);
            blockingProbability = -Math.expm1(-logRho)
                    / -Math.expm1(-stateCountAsDouble * logRho);
        }
        emptyProbability = clampProbability(emptyProbability, "empty-system probability");
        blockingProbability = clampProbability(blockingProbability, "blocking probability");

        double utilization = calculateUtilization(
                logRho,
                emptyProbability,
                systemCapacity,
                stateCountAsDouble
        );
        utilization = clampProbability(utilization, "utilization");

        // In overload, mu * U avoids cancellation in lambda * (1 - Pblock) when Pblock
        // rounds to one; both expressions are equal in stationary equilibrium.
        double throughput = logRho > 0.0
                ? serviceRate * utilization
                : arrivalRate * (1.0 - blockingProbability);
        if (!Double.isFinite(throughput) || throughput <= 0.0) {
            throw new IllegalArgumentException(
                    "Effective throughput is not representable as a finite positive value"
            );
        }

        PopulationMean systemMean = calculateAverageNumberInSystem(
                logRho,
                systemCapacity,
                stateCountAsDouble,
                utilization
        );
        double queueMean;
        double logQueueMean;
        if (systemCapacity == 1) {
            queueMean = 0.0;
            logQueueMean = Double.NEGATIVE_INFINITY;
        } else if (logRho < 0.0
                && Math.abs(stateCountAsDouble * logRho) > NEAR_ONE_SERIES_LIMIT) {
            LogValue queue = calculateUnderloadedQueueMean(
                    logRho,
                    systemCapacity,
                    stateCountAsDouble
            );
            logQueueMean = queue.logValue();
            queueMean = Math.exp(logQueueMean);
        } else {
            queueMean = clampPopulation(
                    systemMean.value() - utilization,
                    systemCapacity - 1.0,
                    "average queue length"
            );
            logQueueMean = queueMean > 0.0
                    ? Math.log(queueMean)
                    : Double.NEGATIVE_INFINITY;
        }

        double logThroughput = Math.log(throughput);
        double averageTimeInSystem = expMetric(
                systemMean.logValue() - logThroughput,
                "average time in system"
        );
        double averageWaitingTime = logQueueMean == Double.NEGATIVE_INFINITY
                ? 0.0
                : expMetric(logQueueMean - logThroughput, "average waiting time");

        return new MM1KTheoreticalMetrics(
                blockingProbability,
                throughput,
                utilization,
                systemMean.value(),
                queueMean,
                new SimDuration(averageTimeInSystem),
                new SimDuration(averageWaitingTime)
        );
    }

    private static double logRateRatio(double arrivalRate, double serviceRate) {
        if (arrivalRate == serviceRate) {
            return 0.0;
        }

        double relativeDifference = (arrivalRate - serviceRate) / serviceRate;
        if (Double.isFinite(relativeDifference) && Math.abs(relativeDifference) <= 0.5) {
            return Math.log1p(relativeDifference);
        }
        return Math.log(arrivalRate) - Math.log(serviceRate);
    }

    private static double calculateUtilization(
            double logRho,
            double emptyProbability,
            int systemCapacity,
            double stateCount
    ) {
        if (logRho == 0.0) {
            return (double) systemCapacity / stateCount;
        }
        if (logRho > 0.0) {
            return 1.0 - emptyProbability;
        }

        double logUtilization = logRho
                + Math.log(-Math.expm1((double) systemCapacity * logRho))
                - Math.log(-Math.expm1(stateCount * logRho));
        return Math.exp(logUtilization);
    }

    private static PopulationMean calculateAverageNumberInSystem(
            double logRho,
            int systemCapacity,
            double stateCount,
            double utilization
    ) {
        if (logRho == 0.0) {
            double mean = systemCapacity / 2.0;
            return new PopulationMean(mean, Math.log(mean));
        }

        double scaledLogRho = stateCount * logRho;
        if (Math.abs(scaledLogRho) <= NEAR_ONE_SERIES_LIMIT) {
            double mean = nearOneAveragePopulation(logRho, stateCount);
            return new PopulationMean(mean, Math.log(mean));
        }

        if (logRho < 0.0) {
            double logFirstTerm = logRho - Math.log(-Math.expm1(logRho));
            double logSecondTerm = Math.log(stateCount)
                    + scaledLogRho
                    - Math.log(-Math.expm1(scaledLogRho));
            double secondToFirst = Math.exp(logSecondTerm - logFirstTerm);
            if (!(secondToFirst < 1.0)) {
                throw new IllegalArgumentException(
                        "Average population is not numerically representable"
                );
            }
            double logMean = logFirstTerm + Math.log1p(-secondToFirst);
            double mean = Math.exp(logMean);
            return new PopulationMean(
                    clampPopulation(mean, systemCapacity, "average number in system"),
                    logMean
            );
        }

        double mean = stateCount / -Math.expm1(-scaledLogRho)
                - 1.0 / -Math.expm1(-logRho);
        mean = clampPopulation(mean, systemCapacity, "average number in system");
        return new PopulationMean(mean, Math.log(mean));
    }

    /**
     * Expanding the derivative of the finite geometric sum around log(rho) = 0 avoids
     * subtracting two terms of order 1/log(rho) to obtain a mean of order K.
     */
    private static double nearOneAveragePopulation(double logRho, double stateCount) {
        double y = stateCount * logRho;
        double inverseStateCount = 1.0 / stateCount;
        double ySquared = y * y;
        double normalizedMean = (1.0 - inverseStateCount) / 2.0
                + (1.0 - Math.pow(inverseStateCount, 2)) * y / 12.0
                - (1.0 - Math.pow(inverseStateCount, 4)) * y * ySquared / 720.0
                + (1.0 - Math.pow(inverseStateCount, 6))
                        * y * ySquared * ySquared / 30_240.0
                - (1.0 - Math.pow(inverseStateCount, 8))
                        * y * ySquared * ySquared * ySquared / 1_209_600.0
                + (1.0 - Math.pow(inverseStateCount, 10))
                        * y * ySquared * ySquared * ySquared * ySquared / 47_900_160.0;
        return stateCount * normalizedMean;
    }

    private static LogValue calculateUnderloadedQueueMean(
            double logRho,
            int systemCapacity,
            double stateCount
    ) {
        // This reduced geometric sum avoids subtracting two nearly equal L and U values.
        double queueCapacity = systemCapacity - 1.0;
        double exponent = queueCapacity * logRho;
        double geometricNumerator = -Math.expm1(exponent)
                - queueCapacity * Math.exp(exponent) * -Math.expm1(logRho);
        if (!Double.isFinite(geometricNumerator) || geometricNumerator <= 0.0) {
            throw new IllegalArgumentException(
                    "Average queue length is not numerically representable"
            );
        }

        double logDenominator = Math.log(-Math.expm1(logRho))
                + Math.log(-Math.expm1(stateCount * logRho));
        double logMean = 2.0 * logRho
                + Math.log(geometricNumerator)
                - logDenominator;
        double queueMean = Math.exp(logMean);
        return new LogValue(
                logMean,
                clampPopulation(queueMean, systemCapacity - 1.0, "average queue length")
        );
    }

    private static double clampProbability(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " is not finite");
        }
        if (value < 0.0 && value >= -PROBABILITY_ROUNDOFF_TOLERANCE) {
            return 0.0;
        }
        if (value > 1.0 && value <= 1.0 + PROBABILITY_ROUNDOFF_TOLERANCE) {
            return 1.0;
        }
        if (value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException(name + " is outside [0, 1]");
        }
        return value;
    }

    private static double clampPopulation(double value, double maximum, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " is not finite");
        }
        double tolerance = 32.0 * Math.ulp(Math.max(1.0, maximum));
        if (value < 0.0 && value >= -tolerance) {
            return 0.0;
        }
        if (value > maximum && value <= maximum + tolerance) {
            return maximum;
        }
        if (value < 0.0 || value > maximum) {
            throw new IllegalArgumentException(name + " is outside its valid range");
        }
        return value;
    }

    private static double expMetric(double logValue, String name) {
        double value = Math.exp(logValue);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " is not representable as a finite value");
        }
        return value;
    }

    private static void requirePositiveFiniteRate(double rate, String name) {
        if (!Double.isFinite(rate) || rate <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }

    private record PopulationMean(double value, double logValue) {
    }

    private record LogValue(double logValue, double value) {
    }
}
