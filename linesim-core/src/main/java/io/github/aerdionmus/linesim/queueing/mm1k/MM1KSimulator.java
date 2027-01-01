package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.DiscreteEventSimulation;
import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;
import io.github.aerdionmus.linesim.random.ExponentialSampler;
import io.github.aerdionmus.linesim.random.RandomStreams;
import io.github.aerdionmus.linesim.simulation.SimulationRunner;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Runs finite-horizon M/M/1/K simulations with block-and-reject capacity handling.
 *
 * <p>Each invocation of {@link #run()} creates fresh event and random-stream state from the
 * configured seed, making repeated runs reproducible.</p>
 */
public final class MM1KSimulator implements SimulationRunner<MM1KResult> {

    private final MM1KConfig config;

    /**
     * Creates a simulator for the supplied configuration.
     *
     * @param config finite-horizon simulation configuration
     * @throws NullPointerException if {@code config} is null
     */
    public MM1KSimulator(MM1KConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    /**
     * Runs the configured simulation through measurement and post-measurement draining.
     *
     * @return measurement, blocking, and accepted-cohort customer metrics
     * @throws IllegalStateException if event or metric values are not representable, or
     *     customer and capacity accounting does not balance
     */
    public MM1KResult run() {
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

        private final MM1KConfig config;
        private final DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        private final SimTime warmUpEnd;
        private final SimTime measurementEnd;
        private final ExponentialSampler arrivalSampler;
        private final ExponentialSampler serviceSampler;
        private final ArrayDeque<Customer> waitingCustomers = new ArrayDeque<>();

        private Customer customerInService;
        private long systemPopulation;
        private long offeredCohortArrivals;
        private long acceptedCohortArrivals;
        private long blockedCohortArrivals;
        private long completedAcceptedCohortCustomers;
        private long departuresDuringMeasurement;
        private double totalCohortWaitingTime;
        private double totalCohortSystemTime;
        private TimeMeasurements timeMeasurements;

        private RunState(MM1KConfig config) {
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
            if (measurementCohort) {
                offeredCohortArrivals = Math.incrementExact(offeredCohortArrivals);
            }

            if (systemPopulation == config.systemCapacity()) {
                if (measurementCohort) {
                    blockedCohortArrivals = Math.incrementExact(blockedCohortArrivals);
                }
            } else {
                Customer customer = new Customer(arrivalTime, measurementCohort);
                if (measurementCohort) {
                    acceptedCohortArrivals = Math.incrementExact(acceptedCohortArrivals);
                }

                if (customerInService == null) {
                    if (!waitingCustomers.isEmpty()) {
                        throw new IllegalStateException(
                                "An idle server cannot coexist with a nonempty waiting queue"
                        );
                    }
                    customerInService = customer;
                    beginService(currentSimulation, customer);
                } else {
                    waitingCustomers.addLast(customer);
                }
                systemPopulation++;
                verifySystemPopulation();
            }

            recordStateTransition(currentSimulation.currentTime());
            scheduleNextArrival();
        }

        private void beginService(
                DiscreteEventSimulation currentSimulation,
                Customer customer
        ) {
            customer.serviceStartTime = currentSimulation.currentTime();
            SimDuration serviceDuration = serviceSampler.sample();
            currentSimulation.scheduleAfter(serviceDuration, this::handleDeparture);
        }

        private void handleDeparture(DiscreteEventSimulation currentSimulation) {
            if (customerInService == null || systemPopulation <= 0L) {
                throw new IllegalStateException("Departure occurred while the server was idle");
            }

            SimTime departureTime = currentSimulation.currentTime();
            if (departureTime.compareTo(warmUpEnd) > 0
                    && departureTime.compareTo(measurementEnd) <= 0) {
                departuresDuringMeasurement = Math.incrementExact(departuresDuringMeasurement);
            }

            Customer completedCustomer = customerInService;
            if (completedCustomer.measurementCohort) {
                recordCohortCompletion(completedCustomer, departureTime);
            }

            systemPopulation--;
            if (waitingCustomers.isEmpty()) {
                customerInService = null;
            } else {
                customerInService = waitingCustomers.removeFirst();
                beginService(currentSimulation, customerInService);
            }

            verifySystemPopulation();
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
            completedAcceptedCohortCustomers = Math.incrementExact(
                    completedAcceptedCohortCustomers
            );
        }

        private void beginMeasurement() {
            timeMeasurements = new TimeMeasurements(
                    simulation.currentTime(),
                    systemPopulation,
                    waitingCustomers.size(),
                    customerInService != null,
                    config.measurementDuration().value()
            );
        }

        private TimeWeightedMetrics finishMeasurement() {
            if (timeMeasurements == null) {
                throw new IllegalStateException("Measurement was not initialized");
            }
            return timeMeasurements.finish(
                    measurementEnd,
                    config.systemCapacity()
            );
        }

        private void recordStateTransition(SimTime time) {
            if (timeMeasurements != null) {
                timeMeasurements.transition(
                        time,
                        systemPopulation,
                        waitingCustomers.size(),
                        customerInService != null
                );
            }
        }

        private void verifySystemPopulation() {
            long expectedPopulation = waitingCustomers.size()
                    + (customerInService == null ? 0L : 1L);
            if (systemPopulation != expectedPopulation
                    || systemPopulation > config.systemCapacity()) {
                throw new IllegalStateException("System population accounting is inconsistent");
            }
            if (customerInService == null && !waitingCustomers.isEmpty()) {
                throw new IllegalStateException(
                        "An idle server cannot coexist with a nonempty waiting queue"
                );
            }
        }

        private MM1KResult buildResult(TimeWeightedMetrics timeMetrics) {
            if (offeredCohortArrivals
                    != acceptedCohortArrivals + blockedCohortArrivals) {
                throw new IllegalStateException(
                        "Offered arrivals do not equal accepted plus blocked arrivals"
                );
            }
            if (acceptedCohortArrivals != completedAcceptedCohortCustomers) {
                throw new IllegalStateException(
                        "Accepted cohort arrivals and completions do not balance"
                );
            }
            if (systemPopulation != 0L
                    || customerInService != null
                    || !waitingCustomers.isEmpty()) {
                throw new IllegalStateException("Simulation drain left customers in the system");
            }

            double throughput = departuresDuringMeasurement
                    / config.measurementDuration().value();
            if (!Double.isFinite(throughput)) {
                throw new IllegalStateException("Measurement throughput is not finite");
            }

            OptionalDouble blockingProbability = offeredCohortArrivals > 0L
                    ? OptionalDouble.of(
                            blockedCohortArrivals / (double) offeredCohortArrivals
                    )
                    : OptionalDouble.empty();
            OptionalDouble averageWaitingTime = OptionalDouble.empty();
            OptionalDouble averageTimeInSystem = OptionalDouble.empty();
            if (completedAcceptedCohortCustomers > 0L) {
                averageWaitingTime = OptionalDouble.of(
                        totalCohortWaitingTime / completedAcceptedCohortCustomers
                );
                averageTimeInSystem = OptionalDouble.of(
                        totalCohortSystemTime / completedAcceptedCohortCustomers
                );
            }

            return new MM1KResult(
                    config,
                    offeredCohortArrivals,
                    acceptedCohortArrivals,
                    blockedCohortArrivals,
                    completedAcceptedCohortCustomers,
                    departuresDuringMeasurement,
                    throughput,
                    timeMetrics.utilization,
                    timeMetrics.averageNumberInSystem,
                    timeMetrics.averageQueueLength,
                    averageWaitingTime,
                    averageTimeInSystem
            );
        }
    }

    private static final class TimeMeasurements {

        private final double measurementDuration;
        private SimTime lastUpdateTime;
        private long previousSystemPopulation;
        private long previousQueuePopulation;
        private boolean previousServerBusy;
        private double normalizedSystemPopulationArea;
        private double normalizedQueuePopulationArea;
        private double normalizedServerBusyTime;
        private boolean active = true;

        private TimeMeasurements(
                SimTime startTime,
                long systemPopulation,
                long queuePopulation,
                boolean serverBusy,
                double measurementDuration
        ) {
            lastUpdateTime = startTime;
            previousSystemPopulation = systemPopulation;
            previousQueuePopulation = queuePopulation;
            previousServerBusy = serverBusy;
            this.measurementDuration = measurementDuration;
        }

        private void transition(
                SimTime time,
                long systemPopulation,
                long queuePopulation,
                boolean serverBusy
        ) {
            if (!active) {
                return;
            }
            integrateUntil(time);
            previousSystemPopulation = systemPopulation;
            previousQueuePopulation = queuePopulation;
            previousServerBusy = serverBusy;
        }

        private TimeWeightedMetrics finish(SimTime endTime, int systemCapacity) {
            if (!active) {
                throw new IllegalStateException("Time-weighted measurement already finalized");
            }
            integrateUntil(endTime);
            active = false;

            double averageNumberInSystem = Math.min(
                    systemCapacity,
                    normalizedSystemPopulationArea
            );
            double averageQueueLength = Math.min(
                    systemCapacity - 1.0,
                    normalizedQueuePopulationArea
            );
            double utilization = Math.min(1.0, normalizedServerBusyTime);
            if (!Double.isFinite(averageNumberInSystem)
                    || !Double.isFinite(averageQueueLength)
                    || !Double.isFinite(utilization)
                    || averageNumberInSystem < 0.0
                    || averageQueueLength < 0.0
                    || utilization < 0.0) {
                throw new IllegalStateException("Time-weighted metrics are not representable");
            }
            return new TimeWeightedMetrics(
                    utilization,
                    averageNumberInSystem,
                    averageQueueLength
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
            if (previousServerBusy) {
                normalizedServerBusyTime += intervalFraction;
            }
            if (!Double.isFinite(normalizedSystemPopulationArea)
                    || !Double.isFinite(normalizedQueuePopulationArea)
                    || !Double.isFinite(normalizedServerBusyTime)) {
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
