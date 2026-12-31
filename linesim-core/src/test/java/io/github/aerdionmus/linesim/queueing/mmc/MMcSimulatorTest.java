package io.github.aerdionmus.linesim.queueing.mmc;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Config;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Result;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Simulator;
import io.github.aerdionmus.linesim.random.ExponentialSampler;
import io.github.aerdionmus.linesim.random.RandomStreams;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MMcSimulatorTest {

    @Test
    void producesValidResultAndDerivedProbabilityOfWaiting() {
        MMcConfig config = config(0.8, 1.2, 3, 0.0, 20.0, 42L);

        MMcResult result = new MMcSimulator(config).run();

        assertEquals(config, result.config());
        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
        assertTrue(result.departuresDuringMeasurement() >= 0L);
        assertEquals(
                result.departuresDuringMeasurement() / config.measurementDuration().value(),
                result.throughput(),
                1.0e-12
        );
        assertTrue(result.utilization() >= 0.0 && result.utilization() <= 1.0);
        assertTrue(result.averageNumberInSystem() >= 0.0);
        assertTrue(result.averageQueueLength() >= 0.0);
        if (result.measurementCohortArrivals() == 0L) {
            assertTrue(result.probabilityOfWaiting().isEmpty());
        } else {
            assertEquals(
                    result.measurementCohortCustomersWhoWaited()
                            / (double) result.measurementCohortArrivals(),
                    result.probabilityOfWaiting().orElseThrow(),
                    0.0
            );
        }
    }

    @Test
    void sameSeedAndConfigurationProduceIdenticalResults() {
        MMcConfig config = config(0.9, 1.4, 4, 3.0, 25.0, 9876L);

        MMcResult first = new MMcSimulator(config).run();
        MMcResult second = new MMcSimulator(config).run();

        assertEquals(first, second);
    }

    @Test
    void differentSeedsProduceDifferentSimulationOutcomes() {
        MMcResult first = new MMcSimulator(
                config(0.8, 1.0, 2, 100.0, 1_000.0, 101L)
        ).run();
        MMcResult second = new MMcSimulator(
                config(0.8, 1.0, 2, 100.0, 1_000.0, 202L)
        ).run();

        assertTrue(
                first.departuresDuringMeasurement() != second.departuresDuringMeasurement()
                        || first.utilization() != second.utilization()
                        || first.averageNumberInSystem() != second.averageNumberInSystem()
                        || first.averageQueueLength() != second.averageQueueLength(),
                "Different fixed seeds should produce at least one different outcome metric"
        );
    }

    @Test
    void oneServerMatchesMm1WithTheSameRandomStreams() {
        double arrivalRate = 0.8;
        double serviceRate = 1.1;
        double warmUp = 2.0;
        double measurement = 50.0;
        long seed = 123456L;
        MMcResult mmc = new MMcSimulator(
                config(arrivalRate, serviceRate, 1, warmUp, measurement, seed)
        ).run();
        MM1Result mm1 = new MM1Simulator(
                new MM1Config(
                        arrivalRate,
                        serviceRate,
                        duration(warmUp),
                        duration(measurement),
                        seed
                )
        ).run();

        assertEquals(mm1.measurementCohortArrivals(), mmc.measurementCohortArrivals());
        assertEquals(
                mm1.completedMeasurementCohortCustomers(),
                mmc.completedMeasurementCohortCustomers()
        );
        assertEquals(mm1.departuresDuringMeasurement(), mmc.departuresDuringMeasurement());
        assertEquals(mm1.throughput(), mmc.throughput(), 0.0);
        assertEquals(mm1.utilization(), mmc.utilization(), 0.0);
        assertEquals(mm1.averageNumberInSystem(), mmc.averageNumberInSystem(), 0.0);
        assertEquals(mm1.averageQueueLength(), mmc.averageQueueLength(), 0.0);
        assertEquals(mm1.averageTimeInSystem(), mmc.averageTimeInSystem());
        assertEquals(mm1.averageWaitingTime(), mmc.averageWaitingTime());
    }

    @Test
    void emptyCohortHasEmptyCustomerAveragesAndProbability() {
        MMcResult result = new MMcSimulator(
                config(1.0, 1.0, 3, 0.0, Double.MIN_VALUE, 17L)
        ).run();

        assertEquals(0L, result.measurementCohortArrivals());
        assertEquals(0L, result.measurementCohortCustomersWhoWaited());
        assertEquals(0.0, result.throughput());
        assertEquals(0.0, result.averageNumberInSystem());
        assertEquals(0.0, result.averageQueueLength());
        assertTrue(result.averageTimeInSystem().isEmpty());
        assertTrue(result.averageWaitingTime().isEmpty());
        assertTrue(result.probabilityOfWaiting().isEmpty());
    }

    @Test
    void arrivalExactlyAtMeasurementEndIsIncludedAndCompletedDuringDraining() {
        long seed = 24680L;
        double arrivalRate = 0.8;
        double serviceRate = 1.0;
        RandomStreams streams = new RandomStreams(seed);
        double firstInterarrival = new ExponentialSampler(
                arrivalRate,
                streams.arrival()
        ).sample().value();
        double firstServiceDuration = new ExponentialSampler(
                serviceRate,
                streams.service()
        ).sample().value();
        SimTime measurementEnd = SimTime.ZERO.plus(duration(firstInterarrival));
        SimTime firstDeparture = measurementEnd.plus(duration(firstServiceDuration));

        MMcResult result = new MMcSimulator(
                config(arrivalRate, serviceRate, 2, 0.0, firstInterarrival, seed)
        ).run();

        assertTrue(firstDeparture.compareTo(measurementEnd) > 0);
        assertEquals(1L, result.measurementCohortArrivals());
        assertEquals(1L, result.completedMeasurementCohortCustomers());
        assertTrue(result.averageTimeInSystem().isPresent());
        assertTrue(result.averageWaitingTime().isPresent());
        assertEquals(0.0, result.averageWaitingTime().orElseThrow().value(), 0.0);
        assertEquals(firstServiceDuration, result.averageTimeInSystem().orElseThrow().value());
        assertEquals(0L, result.departuresDuringMeasurement());
        assertTrue(result.probabilityOfWaiting().isPresent());
        assertEquals(0.0, result.probabilityOfWaiting().orElseThrow(), 0.0);
    }

    @Test
    void utilizationIsTheFractionOfAllServersBusy() {
        long seed = 75L;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivals = new ExponentialSampler(1.0, streams.arrival());
        double firstArrival = arrivals.sample().value();
        double secondInterarrival = arrivals.sample().value();
        double firstService = new ExponentialSampler(1.0, streams.service())
                .sample()
                .value();
        double measurementDuration = firstArrival
                + Math.min(secondInterarrival, firstService) / 2.0;

        MMcResult result = new MMcSimulator(
                config(1.0, 1.0, 3, 0.0, measurementDuration, seed)
        ).run();

        double occupiedFraction = (measurementDuration - firstArrival) / measurementDuration;
        assertEquals(1L, result.measurementCohortArrivals());
        assertEquals(0L, result.measurementCohortCustomersWhoWaited());
        assertEquals(occupiedFraction, result.averageNumberInSystem(), 1.0e-12);
        assertEquals(0.0, result.averageQueueLength(), 0.0);
        assertEquals(occupiedFraction / 3.0, result.utilization(), 1.0e-12);
    }

    @Test
    void utilizationIsOneWhenEveryServerStaysBusyThroughoutMeasurement() {
        long seed = 8642L;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivals = new ExponentialSampler(1.0, streams.arrival());
        double firstArrival = arrivals.sample().value();
        double secondArrival = firstArrival + arrivals.sample().value();
        double thirdArrival = secondArrival + arrivals.sample().value();
        double fourthArrival = thirdArrival + arrivals.sample().value();

        ExponentialSampler unitServices = new ExponentialSampler(1.0, streams.service());
        double firstServiceUnit = unitServices.sample().value();
        double secondServiceUnit = unitServices.sample().value();
        double thirdServiceUnit = unitServices.sample().value();
        double serviceRate = Math.min(
                firstServiceUnit,
                Math.min(secondServiceUnit, thirdServiceUnit)
        ) / (10.0 * fourthArrival);
        double firstDeparture = firstArrival + firstServiceUnit / serviceRate;
        double secondDeparture = secondArrival + secondServiceUnit / serviceRate;
        double thirdDeparture = thirdArrival + thirdServiceUnit / serviceRate;
        double warmUpEnd = thirdArrival + (fourthArrival - thirdArrival) / 2.0;
        double firstDepartureAfterWarmUp = Math.min(
                firstDeparture,
                Math.min(secondDeparture, thirdDeparture)
        );
        double measurementDuration = (
                Math.min(fourthArrival, firstDepartureAfterWarmUp) - warmUpEnd
        ) / 2.0;

        MMcResult result = new MMcSimulator(
                config(1.0, serviceRate, 3, warmUpEnd, measurementDuration, seed)
        ).run();

        assertEquals(0L, result.measurementCohortArrivals());
        assertEquals(3.0, result.averageNumberInSystem(), 1.0e-12);
        assertEquals(0.0, result.averageQueueLength(), 0.0);
        assertEquals(1.0, result.utilization(), 0.0);
    }

    @Test
    void cohortCustomersAreMeasuredEvenWhenTheyCompleteDuringDraining() {
        long seed = 1234L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(
                arrivalRate,
                streams.arrival()
        );
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double firstService = new ExponentialSampler(serviceRate, streams.service())
                .sample()
                .value();
        double measurementDuration = firstArrival + firstService / 2.0;

        MMcResult result = new MMcSimulator(
                config(arrivalRate, serviceRate, 2, 0.0, measurementDuration, seed)
        ).run();

        assertTrue(firstArrival + secondInterarrival > measurementDuration);
        double expectedAverage = (measurementDuration - firstArrival) / measurementDuration;
        assertEquals(1L, result.measurementCohortArrivals());
        assertEquals(1L, result.completedMeasurementCohortCustomers());
        assertEquals(0L, result.departuresDuringMeasurement());
        assertEquals(0.0, result.throughput());
        assertEquals(expectedAverage, result.averageNumberInSystem(), 1.0e-12);
        assertEquals(0.0, result.averageQueueLength(), 0.0);
        assertEquals(expectedAverage / 2.0, result.utilization(), 1.0e-12);
        assertTrue(result.averageTimeInSystem().isPresent());
        assertTrue(result.averageWaitingTime().isPresent());
    }

    @Test
    void warmUpDepartureDuringMeasurementCountsAsThroughputNotCohortCompletion() {
        long seed = 4321L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(
                arrivalRate,
                streams.arrival()
        );
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double serviceDuration = new ExponentialSampler(serviceRate, streams.service())
                .sample()
                .value();
        double warmUpEnd = firstArrival + serviceDuration / 2.0;
        double measurementEnd = firstArrival + serviceDuration * 1.5;
        double measurementDuration = measurementEnd - warmUpEnd;

        MMcResult result = new MMcSimulator(
                config(arrivalRate, serviceRate, 2, warmUpEnd, measurementDuration, seed)
        ).run();

        assertTrue(firstArrival + secondInterarrival > measurementEnd);
        assertEquals(0L, result.measurementCohortArrivals());
        assertEquals(1L, result.departuresDuringMeasurement());
        assertEquals(1.0 / measurementDuration, result.throughput(), 1.0e-9);
        assertTrue(result.averageTimeInSystem().isEmpty());
        assertTrue(result.averageWaitingTime().isEmpty());
    }

    @Test
    void departureAtMeasurementEndIsIncluded() {
        long seed = 9876L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(
                arrivalRate,
                streams.arrival()
        );
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double serviceDuration = new ExponentialSampler(serviceRate, streams.service())
                .sample()
                .value();
        double warmUpEnd = firstArrival + serviceDuration / 2.0;
        double departureTime = firstArrival + serviceDuration;
        double measurementDuration = departureTime - warmUpEnd;
        double configuredEnd = new SimTime(warmUpEnd)
                .plus(duration(measurementDuration))
                .value();

        MMcResult result = new MMcSimulator(
                config(arrivalRate, serviceRate, 2, warmUpEnd, measurementDuration, seed)
        ).run();

        assertEquals(departureTime, configuredEnd);
        assertTrue(firstArrival + secondInterarrival > departureTime);
        assertEquals(1L, result.departuresDuringMeasurement());
        assertEquals(1.0 / measurementDuration, result.throughput(), 1.0e-8);
    }

    @Test
    void multipleWaitingCustomersAreServedInSharedFifoOrder() {
        long seed = 6161L;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivals = new ExponentialSampler(1.0, streams.arrival());
        double firstArrival = arrivals.sample().value();
        double secondArrival = firstArrival + arrivals.sample().value();
        double thirdArrival = secondArrival + arrivals.sample().value();
        double fourthArrival = thirdArrival + arrivals.sample().value();
        double fifthInterarrival = arrivals.sample().value();
        ExponentialSampler unitServices = new ExponentialSampler(1.0, streams.service());
        double firstServiceUnit = unitServices.sample().value();
        double secondServiceUnit = unitServices.sample().value();
        double thirdServiceUnit = unitServices.sample().value();

        double serviceRate = Math.min(firstServiceUnit, secondServiceUnit)
                / (10.0 * fourthArrival);
        double firstService = firstServiceUnit / serviceRate;
        double secondService = secondServiceUnit / serviceRate;
        double firstDeparture = Math.min(
                firstArrival + firstService,
                secondArrival + secondService
        );
        double secondDeparture = Math.max(
                firstArrival + firstService,
                secondArrival + secondService
        );
        double thirdService = thirdServiceUnit / serviceRate;
        double thirdDeparture = firstDeparture + thirdService;
        double horizonGap = Math.min(fifthInterarrival, firstDeparture - fourthArrival);
        double measurementEnd = fourthArrival + horizonGap / 2.0;
        double measurementDuration = measurementEnd;

        MMcResult result = new MMcSimulator(
                config(1.0, serviceRate, 2, 0.0, measurementDuration, seed)
        ).run();

        assertTrue(firstDeparture > fourthArrival);
        assertTrue(thirdDeparture < secondDeparture);
        assertTrue(fourthArrival < measurementEnd);
        assertEquals(4L, result.measurementCohortArrivals());
        assertEquals(2L, result.measurementCohortCustomersWhoWaited());
        assertEquals(0L, result.departuresDuringMeasurement());
        assertEquals(
                ((firstDeparture - thirdArrival) + (thirdDeparture - fourthArrival)) / 4.0,
                result.averageWaitingTime().orElseThrow().value(),
                1.0e-10
        );
        assertEquals(OptionalDouble.of(0.5), result.probabilityOfWaiting());
    }

    @Test
    void finiteHorizonOverloadedConfigurationCanRun() {
        MMcResult result = new MMcSimulator(
                config(4.0, 1.0, 2, 0.0, 10.0, 33L)
        ).run();

        assertTrue(result.throughput() >= 0.0);
        assertTrue(result.averageNumberInSystem() >= 0.0);
        assertTrue(result.averageQueueLength() >= 0.0);
        assertTrue(result.utilization() >= 0.0 && result.utilization() <= 1.0);
        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
    }

    @Test
    void resultRejectsInvalidCountsOptionalsAndMetrics() {
        MMcConfig config = config(1.0, 2.0, 2, 0.0, 1.0, 1L);
        Optional<SimDuration> noAverage = Optional.empty();
        Optional<SimDuration> average = Optional.of(duration(1.0));

        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcResult(
                        config, 1L, 0L, 0L, 0L, 0.0, 0.0, 0.0, 0.0, noAverage, noAverage
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcResult(
                        config, 1L, 1L, 0L, 2L, 0.0, 0.0, 0.0, 0.0, average, average
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcResult(
                        config, 0L, 0L, -1L, 0L, 0.0, 0.0, 0.0, 0.0, noAverage, noAverage
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MMcResult(
                        config, 0L, 0L, 0L, 0L, 0.0, 1.1, 0.0, 0.0, noAverage, noAverage
                )
        );
        assertThrows(
                NullPointerException.class,
                () -> new MMcResult(
                        config, 1L, 1L, 0L, 0L, 0.0, 0.0, 0.0, 0.0, null, average
                )
        );
    }

    private static MMcConfig config(
            double arrivalRate,
            double serviceRate,
            int serverCount,
            double warmUp,
            double measurement,
            long seed
    ) {
        return new MMcConfig(
                arrivalRate,
                serviceRate,
                serverCount,
                duration(warmUp),
                duration(measurement),
                seed
        );
    }

    private static SimDuration duration(double value) {
        return new SimDuration(value);
    }
}
