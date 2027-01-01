package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.DiscreteEventSimulation;
import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;
import io.github.aerdionmus.linesim.random.ExponentialSampler;
import io.github.aerdionmus.linesim.random.RandomStreams;
import io.github.aerdionmus.linesim.simulation.SimulationRunner;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Optional;

/**
 * Runs finite-horizon M/M/c queueing simulations with one shared FIFO waiting queue.
 *
 * <p>Each invocation of {@link #run()} creates fresh simulation state and random streams from
 * the configured seed, making repeated runs reproducible.</p>
 */
public final class MMcSimulator implements SimulationRunner<MMcResult> {

    private final MMcConfig config;

    /**
     * Creates a simulator for the supplied configuration.
     *
     * @param config finite-horizon simulation configuration
     * @throws NullPointerException if {@code config} is null
     */
    public MMcSimulator(MMcConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    /**
     * Runs the configured simulation through measurement and post-measurement draining.
     *
     * @return time-weighted and measurement-cohort metrics
     * @throws IllegalStateException if an event, customer-time total, or result is not
     *     representable, or if queue/customer accounting does not balance
     */
    public MMcResult run() {
        RunState state = new RunState(config);
        state.scheduleNextArrival();

        state.simulation.runUntil(state.warmUpEnd);
        state.beginMeasurement();
        state.simulation.runUntil(state.measurementEnd);
        TimeWeightedMetrics timeWeightedMetrics = state.finishMeasurement();

        state.simulation.run();
        return state.buildResult(timeWeightedMetrics);
    }

    private static final class RunState {

        private final MMcConfig config;
        private final DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        private final SimTime warmUpEnd;
        private final SimTime measurementEnd;
        private final ExponentialSampler arrivalSampler;
        private final ExponentialSampler serviceSampler;
        private final Customer[] customersInService;
        private final ArrayDeque<Integer> idleServers = new ArrayDeque<>();
        private final ArrayDeque<Customer> waitingCustomers = new ArrayDeque<>();

        private int busyServerCount;
        private long cohortArrivals;
        private long completedCohortCustomers;
        private long departuresDuringMeasurement;
        private long cohortCustomersWhoWaited;
        private double totalCohortWaitingTime;
        private double totalCohortSystemTime;
        private TimeMeasurements timeMeasurements;

        private RunState(MMcConfig config) {
            this.config = config;
            warmUpEnd = SimTime.ZERO.plus(config.warmUpDuration());
            measurementEnd = warmUpEnd.plus(config.measurementDuration());

            RandomStreams randomStreams = new RandomStreams(config.seed());
            arrivalSampler = new ExponentialSampler(
                    config.arrivalRate(),
                    randomStreams.arrival()
            );
            serviceSampler = new ExponentialSampler(
                    config.serviceRate(),
                    randomStreams.service()
            );

            customersInService = new Customer[config.serverCount()];
            for (int serverId = 0; serverId < config.serverCount(); serverId++) {
                idleServers.addLast(serverId);
            }
        }

        private void scheduleNextArrival() {
            SimTime now = simulation.currentTime();
            if (now.compareTo(measurementEnd) >= 0) {
                return;
            }

            SimDuration interarrivalTime = arrivalSampler.sample();
            double candidateValue = now.value() + interarrivalTime.value();
            if (!Double.isFinite(candidateValue) || candidateValue > measurementEnd.value()) {
                return;
            }

            SimTime arrivalTime = now.plus(interarrivalTime);
            if (arrivalTime.compareTo(measurementEnd) <= 0) {
                simulation.scheduleAt(arrivalTime, this::handleArrival);
            }
        }

        private void handleArrival(DiscreteEventSimulation currentSimulation) {
            SimTime arrivalTime = currentSimulation.currentTime();
            boolean measurementCohort = arrivalTime.compareTo(warmUpEnd) > 0
                    && arrivalTime.compareTo(measurementEnd) <= 0;
            Customer customer = new Customer(arrivalTime, measurementCohort);
            if (measurementCohort) {
                cohortArrivals = Math.incrementExact(cohortArrivals);
            }

            ensureNoIdleServerWithWaitingQueue();
            if (!idleServers.isEmpty()) {
                int serverId = idleServers.removeFirst();
                if (customersInService[serverId] != null) {
                    throw new IllegalStateException("Idle server is already serving a customer");
                }
                customersInService[serverId] = customer;
                busyServerCount++;
                beginService(currentSimulation, serverId, customer);
            } else {
                waitingCustomers.addLast(customer);
                if (measurementCohort) {
                    cohortCustomersWhoWaited = Math.incrementExact(cohortCustomersWhoWaited);
                }
            }

            recordStateTransition(currentSimulation.currentTime());
            scheduleNextArrival();
        }

        private void beginService(
                DiscreteEventSimulation currentSimulation,
                int serverId,
                Customer customer
        ) {
            customer.serviceStartTime = currentSimulation.currentTime();
            SimDuration serviceDuration = serviceSampler.sample();
            currentSimulation.scheduleAfter(
                    serviceDuration,
                    simulationForCallback -> handleDeparture(simulationForCallback, serverId)
            );
        }

        private void handleDeparture(
                DiscreteEventSimulation currentSimulation,
                int serverId
        ) {
            Customer completedCustomer = customersInService[serverId];
            if (completedCustomer == null || busyServerCount <= 0) {
                throw new IllegalStateException("Departure occurred while the server was idle");
            }

            SimTime departureTime = currentSimulation.currentTime();
            if (departureTime.compareTo(warmUpEnd) > 0
                    && departureTime.compareTo(measurementEnd) <= 0) {
                departuresDuringMeasurement = Math.incrementExact(departuresDuringMeasurement);
            }
            if (completedCustomer.measurementCohort) {
                recordCohortCompletion(completedCustomer, departureTime);
            }

            if (!waitingCustomers.isEmpty()) {
                customersInService[serverId] = waitingCustomers.removeFirst();
                beginService(currentSimulation, serverId, customersInService[serverId]);
            } else {
                customersInService[serverId] = null;
                busyServerCount--;
                idleServers.addLast(serverId);
            }

            ensureNoIdleServerWithWaitingQueue();
            recordStateTransition(currentSimulation.currentTime());
        }

        private void recordCohortCompletion(Customer customer, SimTime completionTime) {
            if (customer.serviceStartTime == null) {
                throw new IllegalStateException("Completed customer never began service");
            }

            double waitingTime = customer.serviceStartTime.value() - customer.arrivalTime.value();
            double systemTime = completionTime.value() - customer.arrivalTime.value();
            if (!Double.isFinite(waitingTime)
                    || waitingTime < 0.0
                    || !Double.isFinite(systemTime)
                    || systemTime < 0.0) {
                throw new IllegalStateException("Cohort customer time is not representable");
            }

            totalCohortWaitingTime += waitingTime;
            totalCohortSystemTime += systemTime;
            if (!Double.isFinite(totalCohortWaitingTime)
                    || !Double.isFinite(totalCohortSystemTime)) {
                throw new IllegalStateException("Cohort customer-time totals overflowed");
            }
            completedCohortCustomers = Math.incrementExact(completedCohortCustomers);
        }

        private void beginMeasurement() {
            timeMeasurements = new TimeMeasurements(
                    simulation.currentTime(),
                    systemPopulation(),
                    waitingCustomers.size(),
                    busyServerCount,
                    config.serverCount(),
                    config.measurementDuration().value()
            );
        }

        private TimeWeightedMetrics finishMeasurement() {
            if (timeMeasurements == null) {
                throw new IllegalStateException("Measurement was not initialized");
            }
            return timeMeasurements.finish(measurementEnd);
        }

        private void recordStateTransition(SimTime time) {
            if (timeMeasurements != null) {
                timeMeasurements.transition(
                        time,
                        systemPopulation(),
                        waitingCustomers.size(),
                        busyServerCount
                );
            }
        }

        private long systemPopulation() {
            return (long) busyServerCount + waitingCustomers.size();
        }

        private void ensureNoIdleServerWithWaitingQueue() {
            if (!idleServers.isEmpty() && !waitingCustomers.isEmpty()) {
                throw new IllegalStateException(
                        "An idle server cannot coexist with a nonempty waiting queue"
                );
            }
        }

        private MMcResult buildResult(TimeWeightedMetrics timeMetrics) {
            if (cohortArrivals != completedCohortCustomers) {
                throw new IllegalStateException(
                        "Measurement-cohort arrivals and completions do not balance"
                );
            }
            if (!waitingCustomers.isEmpty()
                    || busyServerCount != 0
                    || idleServers.size() != config.serverCount()) {
                throw new IllegalStateException("Simulation drain left customers in the system");
            }
            for (Customer customer : customersInService) {
                if (customer != null) {
                    throw new IllegalStateException("Simulation drain left a busy server");
                }
            }

            double throughput = departuresDuringMeasurement
                    / config.measurementDuration().value();
            if (!Double.isFinite(throughput)) {
                throw new IllegalStateException("Measurement throughput is not finite");
            }

            Optional<SimDuration> averageSystemTime = Optional.empty();
            Optional<SimDuration> averageWaitingTime = Optional.empty();
            if (completedCohortCustomers > 0L) {
                averageSystemTime = Optional.of(
                        new SimDuration(totalCohortSystemTime / completedCohortCustomers)
                );
                averageWaitingTime = Optional.of(
                        new SimDuration(totalCohortWaitingTime / completedCohortCustomers)
                );
            }

            return new MMcResult(
                    config,
                    cohortArrivals,
                    completedCohortCustomers,
                    departuresDuringMeasurement,
                    cohortCustomersWhoWaited,
                    throughput,
                    timeMetrics.utilization,
                    timeMetrics.averageNumberInSystem,
                    timeMetrics.averageQueueLength,
                    averageSystemTime,
                    averageWaitingTime
            );
        }
    }

    private static final class TimeMeasurements {

        private final double measurementDuration;
        private final int serverCount;
        private SimTime lastUpdateTime;
        private long previousSystemPopulation;
        private long previousQueuePopulation;
        private int previousBusyServerCount;
        private double normalizedSystemPopulationArea;
        private double normalizedQueuePopulationArea;
        private double normalizedBusyServerTime;
        private boolean active = true;

        private TimeMeasurements(
                SimTime startTime,
                long systemPopulation,
                long queuePopulation,
                int busyServerCount,
                int serverCount,
                double measurementDuration
        ) {
            lastUpdateTime = startTime;
            previousSystemPopulation = systemPopulation;
            previousQueuePopulation = queuePopulation;
            previousBusyServerCount = busyServerCount;
            this.serverCount = serverCount;
            this.measurementDuration = measurementDuration;
        }

        private void transition(
                SimTime time,
                long systemPopulation,
                long queuePopulation,
                int busyServerCount
        ) {
            if (!active) {
                return;
            }
            integrateUntil(time);
            previousSystemPopulation = systemPopulation;
            previousQueuePopulation = queuePopulation;
            previousBusyServerCount = busyServerCount;
        }

        private TimeWeightedMetrics finish(SimTime endTime) {
            if (!active) {
                throw new IllegalStateException("Time-weighted measurement already finalized");
            }
            integrateUntil(endTime);
            active = false;

            double utilization = Math.min(1.0, normalizedBusyServerTime);
            if (!Double.isFinite(normalizedSystemPopulationArea)
                    || !Double.isFinite(normalizedQueuePopulationArea)
                    || !Double.isFinite(utilization)
                    || normalizedSystemPopulationArea < 0.0
                    || normalizedQueuePopulationArea < 0.0
                    || utilization < 0.0) {
                throw new IllegalStateException("Time-weighted metrics are not representable");
            }
            return new TimeWeightedMetrics(
                    utilization,
                    normalizedSystemPopulationArea,
                    normalizedQueuePopulationArea
            );
        }

        private void integrateUntil(SimTime time) {
            double elapsed = time.value() - lastUpdateTime.value();
            if (elapsed < 0.0) {
                throw new IllegalStateException("Measurement time moved backwards");
            }

            double intervalFraction = elapsed / measurementDuration;
            normalizedSystemPopulationArea += intervalFraction * previousSystemPopulation;
            normalizedQueuePopulationArea += intervalFraction * previousQueuePopulation;
            normalizedBusyServerTime += intervalFraction
                    * (previousBusyServerCount / (double) serverCount);
            if (!Double.isFinite(normalizedSystemPopulationArea)
                    || !Double.isFinite(normalizedQueuePopulationArea)
                    || !Double.isFinite(normalizedBusyServerTime)) {
                throw new IllegalStateException("Time-weighted metric accumulation overflowed");
            }
            lastUpdateTime = time;
        }
    }

    private static final class Customer {

        private final SimTime arrivalTime;
        private final boolean measurementCohort;
        private SimTime serviceStartTime;

        private Customer(SimTime arrivalTime, boolean measurementCohort) {
            this.arrivalTime = arrivalTime;
            this.measurementCohort = measurementCohort;
        }
    }

    private record TimeWeightedMetrics(
            double utilization,
            double averageNumberInSystem,
            double averageQueueLength
    ) {
    }
}
