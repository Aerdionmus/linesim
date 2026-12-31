package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;

/**
 * Immutable stationary theoretical metrics for a stable M/M/1 queue.
 *
 * @param utilization server utilization
 * @param averageNumberInSystem expected number of customers in the system
 * @param averageQueueLength expected number of customers waiting in the queue
 * @param averageTimeInSystem expected time in the system
 * @param averageWaitingTime expected waiting time before service
 * @param throughput theoretical throughput in customers per simulation-time unit
 */
public record MM1TheoreticalMetrics(
        double utilization,
        double averageNumberInSystem,
        double averageQueueLength,
        SimDuration averageTimeInSystem,
        SimDuration averageWaitingTime,
        double throughput
) {
}
