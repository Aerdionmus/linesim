package io.github.aerdionmus.linesim.queueing.mm1k;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Config;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Result;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Simulator;
import io.github.aerdionmus.linesim.random.ExponentialSampler;
import io.github.aerdionmus.linesim.random.RandomStreams;
import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MM1KSimulatorTest {

    @Test
    void sameSeedAndConfigurationProduceIdenticalResults() {
        MM1KConfig config = config(0.9, 1.2, 8, 3.0, 25.0, 9876L);

        MM1KResult first = new MM1KSimulator(config).run();
        MM1KResult second = new MM1KSimulator(config).run();

        assertEquals(first, second);
    }

    @Test
    void differentSeedsChangeAtLeastOneSimulationOutcome() {
        MM1KResult first = new MM1KSimulator(
                config(0.8, 1.0, 100, 100.0, 2_000.0, 101L)
        ).run();
        MM1KResult second = new MM1KSimulator(
                config(0.8, 1.0, 100, 100.0, 2_000.0, 202L)
        ).run();

        assertTrue(
                first.departuresDuringMeasurement() != second.departuresDuringMeasurement()
                        || first.utilization() != second.utilization()
                        || first.averageNumberInSystem() != second.averageNumberInSystem()
                        || first.averageQueueLength() != second.averageQueueLength(),
                "At least one simulation outcome should differ for distinct fixed seeds"
        );
    }

    @Test
    void largeCapacityMatchesMm1WhenNoArrivalsAreBlocked() {
        MM1Config mm1Config = new MM1Config(
                0.8,
                1.1,
                new SimDuration(5.0),
                new SimDuration(100.0),
                123_456L
        );
        MM1KConfig mm1kConfig = new MM1KConfig(
                mm1Config.arrivalRate(),
                mm1Config.serviceRate(),
                10_000,
                mm1Config.warmUpDuration(),
                mm1Config.measurementDuration(),
                mm1Config.seed()
        );

        MM1Result mm1 = new MM1Simulator(mm1Config).run();
        MM1KResult mm1k = new MM1KSimulator(mm1kConfig).run();

        assertEquals(0L, mm1k.blockedMeasurementCohortArrivals());
        assertEquals(mm1.measurementCohortArrivals(), mm1k.offeredMeasurementCohortArrivals());
        assertEquals(mm1.measurementCohortArrivals(), mm1k.acceptedMeasurementCohortArrivals());
        assertEquals(mm1.completedMeasurementCohortCustomers(),
                mm1k.completedAcceptedCohortCustomers());
        assertEquals(mm1.departuresDuringMeasurement(), mm1k.departuresDuringMeasurement());
        assertEquals(mm1.throughput(), mm1k.throughput());
        assertEquals(mm1.utilization(), mm1k.utilization());
        assertEquals(mm1.averageNumberInSystem(), mm1k.averageNumberInSystem());
        assertEquals(mm1.averageQueueLength(), mm1k.averageQueueLength());
        assertEquals(
                mm1.averageWaitingTime().orElseThrow().value(),
                mm1k.averageWaitingTime().orElseThrow()
        );
        assertEquals(
                mm1.averageTimeInSystem().orElseThrow().value(),
                mm1k.averageTimeInSystem().orElseThrow()
        );
    }

    @Test
    void capacityOneBlocksArrivalsWhileItsOnlySystemSlotIsOccupied() {
        long seed = 731L;
        double arrivalRate = 1.0;
        RandomStreams arrivalStreams = new RandomStreams(seed);
        ExponentialSampler arrivals = new ExponentialSampler(
                arrivalRate,
                arrivalStreams.arrival()
        );
        double firstInterarrival = arrivals.sample().value();
        double secondInterarrival = arrivals.sample().value();
        double thirdInterarrival = arrivals.sample().value();
        double unitService = new ExponentialSampler(
                1.0,
                new RandomStreams(seed).service()
        ).sample().value();
        double desiredServiceTime = 10.0
                * (firstInterarrival + secondInterarrival + thirdInterarrival);
        double serviceRate = unitService / desiredServiceTime;
        double firstServiceTime = new ExponentialSampler(
                serviceRate,
                new RandomStreams(seed).service()
        ).sample().value();
        double secondArrivalTime = firstInterarrival + secondInterarrival;
        double measurementDuration = secondArrivalTime
                + Math.min(thirdInterarrival, firstServiceTime - secondInterarrival) / 2.0;

        MM1KResult result = new MM1KSimulator(
                config(arrivalRate, serviceRate, 1, 0.0, measurementDuration, seed)
        ).run();

        assertTrue(firstServiceTime > secondInterarrival);
        assertEquals(2L, result.offeredMeasurementCohortArrivals());
        assertEquals(1L, result.acceptedMeasurementCohortArrivals());
        assertEquals(1L, result.blockedMeasurementCohortArrivals());
        assertEquals(1L, result.completedAcceptedCohortCustomers());
        assertEquals(OptionalDouble.of(0.5), result.blockingProbability());
        assertTrue(result.averageWaitingTime().isPresent());
        assertTrue(result.averageTimeInSystem().isPresent());
        assertEquals(0L, result.departuresDuringMeasurement());
    }

    @Test
    void arrivalExactlyAtMeasurementEndIsAcceptedAndDrainedButNotCountedAsDeparture() {
        long seed = 75L;
        double arrivalRate = 1.0;
        double firstInterarrival = new ExponentialSampler(
                arrivalRate,
                new RandomStreams(seed).arrival()
        ).sample().value();
        double unitService = new ExponentialSampler(
                1.0,
                new RandomStreams(seed).service()
        ).sample().value();
        double serviceRate = unitService / (2.0 * firstInterarrival);
        double firstServiceDuration = new ExponentialSampler(
                serviceRate,
                new RandomStreams(seed).service()
        ).sample().value();

        MM1KResult result = new MM1KSimulator(
                config(arrivalRate, serviceRate, 2, 0.0, firstInterarrival, seed)
        ).run();

        assertTrue(firstServiceDuration > firstInterarrival);
        assertEquals(1L, result.offeredMeasurementCohortArrivals());
        assertEquals(1L, result.acceptedMeasurementCohortArrivals());
        assertEquals(1L, result.completedAcceptedCohortCustomers());
        assertTrue(result.averageTimeInSystem().isPresent());
        assertTrue(result.averageWaitingTime().isPresent());
        assertEquals(OptionalDouble.of(0.0), result.blockingProbability());
        assertEquals(0L, result.departuresDuringMeasurement());
        assertEquals(0.0, result.throughput());
        assertEquals(0.0, result.averageQueueLength());
        assertEquals(0.0, result.utilization());
        assertEquals(0.0, result.averageNumberInSystem(), 1.0e-12);
    }

    @Test
    void rejectedArrivalsDoNotEnterTheQueueAndCohortAveragesCanBeEmpty() {
        long seed = 9182L;
        double arrivalRate = 1.0;
        ExponentialSampler arrivals = new ExponentialSampler(
                arrivalRate,
                new RandomStreams(seed).arrival()
        );
        double firstInterarrival = arrivals.sample().value();
        double secondInterarrival = arrivals.sample().value();
        double thirdInterarrival = arrivals.sample().value();
        double unitService = new ExponentialSampler(
                1.0,
                new RandomStreams(seed).service()
        ).sample().value();
        double serviceRate = unitService
                / (10.0 * (secondInterarrival + thirdInterarrival));
        double firstService = new ExponentialSampler(
                serviceRate,
                new RandomStreams(seed).service()
        ).sample().value();
        double warmUp = firstInterarrival + secondInterarrival / 2.0;
        double secondArrivalAfterWarmUp = secondInterarrival / 2.0;
        double measurementEnd = firstInterarrival + secondInterarrival
                + Math.min(thirdInterarrival, firstService - secondInterarrival) / 2.0;
        double measurementDuration = measurementEnd - warmUp;

        MM1KResult result = new MM1KSimulator(
                config(
                        arrivalRate,
                        serviceRate,
                        1,
                        warmUp,
                        measurementDuration,
                        seed
                )
        ).run();

        assertTrue(firstService > secondInterarrival);
        assertTrue(secondArrivalAfterWarmUp < measurementDuration);
        assertEquals(1L, result.offeredMeasurementCohortArrivals());
        assertEquals(0L, result.acceptedMeasurementCohortArrivals());
        assertEquals(1L, result.blockedMeasurementCohortArrivals());
        assertEquals(0L, result.completedAcceptedCohortCustomers());
        assertEquals(OptionalDouble.of(1.0), result.blockingProbability());
        assertFalse(result.averageWaitingTime().isPresent());
        assertFalse(result.averageTimeInSystem().isPresent());
        assertEquals(0L, result.departuresDuringMeasurement());
    }

    @Test
    void sharedWaitingQueueServesAcceptedCustomersInFifoOrder() {
        long seed = 481L;
        double arrivalRate = 1.0;
        ExponentialSampler arrivals = new ExponentialSampler(
                arrivalRate,
                new RandomStreams(seed).arrival()
        );
        double first = arrivals.sample().value();
        double second = arrivals.sample().value();
        double third = arrivals.sample().value();
        double fourth = arrivals.sample().value();
        double fifth = arrivals.sample().value();
        double firstUnitService = new ExponentialSampler(
                1.0,
                new RandomStreams(seed).service()
        ).sample().value();
        double fourthArrivalTime = first + second + third + fourth;
        double serviceRate = firstUnitService / (10.0 * fourthArrivalTime);

        ExponentialSampler services = new ExponentialSampler(
                serviceRate,
                new RandomStreams(seed).service()
        );
        double firstService = services.sample().value();
        double secondService = services.sample().value();
        double thirdService = services.sample().value();
        double firstDepartureTime = first + firstService;
        double secondDepartureTime = firstDepartureTime + secondService;
        double measurementDuration = fourthArrivalTime
                + Math.min(fifth, firstDepartureTime - fourthArrivalTime) / 2.0;
        double expectedWaitingTime = (
                (firstDepartureTime - (first + second))
                        + (secondDepartureTime - (first + second + third))
        ) / 3.0;
        double expectedSystemTime = (
                firstService
                        + (firstDepartureTime - (first + second)) + secondService
                        + (secondDepartureTime - (first + second + third)) + thirdService
        ) / 3.0;

        MM1KResult result = new MM1KSimulator(
                config(arrivalRate, serviceRate, 3, 0.0, measurementDuration, seed)
        ).run();

        assertTrue(firstDepartureTime > fourthArrivalTime);
        assertEquals(4L, result.offeredMeasurementCohortArrivals());
        assertEquals(3L, result.acceptedMeasurementCohortArrivals());
        assertEquals(1L, result.blockedMeasurementCohortArrivals());
        assertEquals(expectedWaitingTime, result.averageWaitingTime().orElseThrow(), 1.0e-10);
        assertEquals(expectedSystemTime, result.averageTimeInSystem().orElseThrow(), 1.0e-10);
    }

    @Test
    void capacityTwoBoundsTimeWeightedPopulationAndLargeCapacityDoesNotPreallocate() {
        MM1KResult capacityTwo = new MM1KSimulator(
                config(4.0, 1.0, 2, 0.0, 20.0, 398L)
        ).run();
        MM1KResult largeCapacity = new MM1KSimulator(
                config(1.0, 1.0, Integer.MAX_VALUE, 0.0, 0.01, 77L)
        ).run();

        assertTrue(capacityTwo.averageNumberInSystem() <= 2.0);
        assertTrue(capacityTwo.averageQueueLength() <= 1.0);
        assertTrue(capacityTwo.blockedMeasurementCohortArrivals() > 0L);
        assertTrue(largeCapacity.averageNumberInSystem() >= 0.0);
    }

    @Test
    void emptyOfferedCohortHasNoBlockingProbabilityOrCustomerAverages() {
        MM1KResult result = new MM1KSimulator(
                config(1.0, 1.0, 3, 0.0, Double.MIN_VALUE, 17L)
        ).run();

        assertEquals(0L, result.offeredMeasurementCohortArrivals());
        assertFalse(result.blockingProbability().isPresent());
        assertFalse(result.averageWaitingTime().isPresent());
        assertFalse(result.averageTimeInSystem().isPresent());
    }

    @Test
    void resultRejectsInconsistentCountsAndInvalidMetrics() {
        MM1KConfig config = config(1.0, 2.0, 3, 0.0, 1.0, 1L);
        OptionalDouble empty = OptionalDouble.empty();

        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KResult(
                        config,
                        2L,
                        1L,
                        0L,
                        1L,
                        0L,
                        0.0,
                        0.0,
                        0.0,
                        0.0,
                        empty,
                        empty
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1KResult(
                        config,
                        0L,
                        0L,
                        0L,
                        0L,
                        0L,
                        0.0,
                        1.1,
                        0.0,
                        0.0,
                        empty,
                        empty
                )
        );
    }

    private static MM1KConfig config(
            double arrivalRate,
            double serviceRate,
            int capacity,
            double warmUp,
            double measurement,
            long seed
    ) {
        return new MM1KConfig(
                arrivalRate,
                serviceRate,
                capacity,
                new SimDuration(warmUp),
                new SimDuration(measurement),
                seed
        );
    }
}
