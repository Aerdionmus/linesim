package io.github.aerdionmus.linesim.queueing.mm1;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.engine.SimTime;
import io.github.aerdionmus.linesim.random.ExponentialSampler;
import io.github.aerdionmus.linesim.random.RandomStreams;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MM1SimulatorTest {

    @Test
    void producesValidResult() {
        MM1Config config = config(0.8, 1.2, 0.0, 10.0, 42L);

        MM1Result result = new MM1Simulator(config).run();

        assertEquals(config, result.config());
        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
        assertTrue(result.departuresDuringMeasurement() >= 0L);
        assertTrue(Double.isFinite(result.throughput()));
        assertTrue(result.throughput() >= 0.0);
        assertEquals(
                result.departuresDuringMeasurement() / config.measurementDuration().value(),
                result.throughput(),
                1.0e-12
        );
        assertTrue(result.utilization() >= 0.0 && result.utilization() <= 1.0);
        assertTrue(result.averageNumberInSystem() >= 0.0);
        assertTrue(result.averageQueueLength() >= 0.0);
    }

    @Test
    void sameSeedAndConfigurationProduceIdenticalResults() {
        MM1Config config = config(0.9, 1.4, 3.0, 25.0, 9876L);

        MM1Result first = new MM1Simulator(config).run();
        MM1Result second = new MM1Simulator(config).run();

        assertEquals(first, second);
    }

    @Test
    void measuredArrivalsEqualCompletedCohortCustomers() {
        MM1Result result = new MM1Simulator(config(1.0, 1.5, 0.0, 20.0, 123L)).run();

        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
    }

    @Test
    void customerAveragesArePresentWhenCohortCustomersExist() {
        long seed = 75L;
        double firstArrival = new ExponentialSampler(
                1.0,
                new RandomStreams(seed).arrival()
        ).sample().value();
        MM1Result result = new MM1Simulator(
                config(1.0, 1.0, 0.0, firstArrival + 1.0, seed)
        ).run();

        assertTrue(result.measurementCohortArrivals() > 0);
        assertTrue(result.averageTimeInSystem().isPresent());
        assertTrue(result.averageWaitingTime().isPresent());
    }

    @Test
    void emptyCohortReturnsEmptyAveragesAndZeroPopulation() {
        MM1Result result = new MM1Simulator(
                config(1.0, 1.0, 0.0, Double.MIN_VALUE, 17L)
        ).run();

        assertEquals(0L, result.measurementCohortArrivals());
        assertEquals(0.0, result.throughput());
        assertEquals(0.0, result.averageNumberInSystem());
        assertEquals(0.0, result.averageQueueLength());
        assertFalse(result.averageTimeInSystem().isPresent());
        assertFalse(result.averageWaitingTime().isPresent());
    }

    @Test
    void supportsZeroWarmUp() {
        MM1Result result = new MM1Simulator(config(1.0, 2.0, 0.0, 5.0, 9L)).run();

        assertEquals(SimDuration.ZERO, result.config().warmUpDuration());
        assertTrue(result.throughput() >= 0.0);
    }

    @Test
    void supportsNonzeroWarmUp() {
        MM1Result result = new MM1Simulator(config(1.0, 2.0, 5.0, 10.0, 19L)).run();

        assertTrue(result.config().warmUpDuration().value() > 0.0);
        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
    }

    @Test
    void finiteHorizonUnstableConfigurationCanRun() {
        MM1Result result = new MM1Simulator(config(2.0, 1.0, 0.0, 10.0, 33L)).run();

        assertTrue(result.throughput() >= 0.0);
        assertTrue(result.averageNumberInSystem() >= 0.0);
        assertTrue(result.averageQueueLength() >= 0.0);
        assertTrue(result.utilization() >= 0.0 && result.utilization() <= 1.0);
    }

    @Test
    void cohortCustomersAreCompletedAndMeasuredAfterTheHorizon() {
        long seed = 1234L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(arrivalRate, streams.arrival());
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double firstService = new ExponentialSampler(
                serviceRate,
                streams.service()
        ).sample().value();
        double measurementDuration = firstArrival + firstService / 2.0;

        MM1Result result = new MM1Simulator(
                config(arrivalRate, serviceRate, 0.0, measurementDuration, seed)
        ).run();

        assertTrue(firstArrival + secondInterarrival > measurementDuration);
        assertEquals(1L, result.measurementCohortArrivals());
        assertEquals(
                result.measurementCohortArrivals(),
                result.completedMeasurementCohortCustomers()
        );
        assertEquals(0L, result.departuresDuringMeasurement());
        assertEquals(0.0, result.throughput());
        assertTrue(result.averageTimeInSystem().isPresent());
        assertTrue(result.averageWaitingTime().isPresent());
    }

    @Test
    void warmUpCustomerDepartureDuringMeasurementCountsTowardThroughput() {
        long seed = 4321L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(arrivalRate, streams.arrival());
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double serviceDuration = new ExponentialSampler(serviceRate, streams.service())
                .sample()
                .value();
        double warmUpEnd = firstArrival + serviceDuration / 2.0;
        double measurementEnd = firstArrival + serviceDuration * 1.5;
        double measurementDuration = measurementEnd - warmUpEnd;

        MM1Result result = new MM1Simulator(
                config(arrivalRate, serviceRate, warmUpEnd, measurementDuration, seed)
        ).run();

        assertTrue(firstArrival + secondInterarrival > measurementEnd);
        assertEquals(0L, result.measurementCohortArrivals());
        assertEquals(1L, result.departuresDuringMeasurement());
        assertEquals(1.0 / measurementDuration, result.throughput(), 1.0e-9);
    }

    @Test
    void departureExactlyAtMeasurementEndIsCounted() {
        long seed = 9876L;
        double arrivalRate = 1.0;
        double serviceRate = 10_000.0;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivalSampler = new ExponentialSampler(arrivalRate, streams.arrival());
        double firstArrival = arrivalSampler.sample().value();
        double secondInterarrival = arrivalSampler.sample().value();
        double serviceDuration = new ExponentialSampler(serviceRate, streams.service())
                .sample()
                .value();
        double warmUpEnd = firstArrival + serviceDuration / 2.0;
        double departureTime = firstArrival + serviceDuration;
        double measurementDuration = departureTime - warmUpEnd;
        double configuredEnd = new SimTime(warmUpEnd)
                .plus(new SimDuration(measurementDuration))
                .value();

        MM1Result result = new MM1Simulator(
                config(arrivalRate, serviceRate, warmUpEnd, measurementDuration, seed)
        ).run();

        assertEquals(departureTime, configuredEnd);
        assertTrue(firstArrival + secondInterarrival > departureTime);
        assertEquals(1L, result.departuresDuringMeasurement());
        assertEquals(1.0 / measurementDuration, result.throughput(), 1.0e-8);
    }

    @Test
    void timeWeightedMetricsExcludePostMeasurementDraining() {
        long seed = 4321L;
        RandomStreams streams = new RandomStreams(seed);
        ExponentialSampler arrivals = new ExponentialSampler(1.0, streams.arrival());
        double firstArrival = arrivals.sample().value();
        double secondInterarrival = arrivals.sample().value();
        double firstService = new ExponentialSampler(1.0, streams.service())
                .sample()
                .value();
        double activeInterval = Math.min(secondInterarrival, firstService) / 2.0;
        double measurementDuration = firstArrival + activeInterval;

        MM1Result result = new MM1Simulator(
                config(1.0, 1.0, 0.0, measurementDuration, seed)
        ).run();

        double expectedAverage = (measurementDuration - firstArrival) / measurementDuration;
        assertEquals(1L, result.measurementCohortArrivals());
        assertEquals(expectedAverage, result.averageNumberInSystem(), 1.0e-12);
        assertEquals(0.0, result.averageQueueLength(), 1.0e-12);
        assertEquals(expectedAverage, result.utilization(), 1.0e-12);
        assertEquals(1L, result.completedMeasurementCohortCustomers());
        assertEquals(0L, result.departuresDuringMeasurement());
        assertEquals(0.0, result.throughput());
    }

    @Test
    void resultRejectsInvalidCohortAndDepartureInvariants() {
        MM1Config config = config(1.0, 2.0, 0.0, 1.0, 1L);
        Optional<SimDuration> noAverage = Optional.empty();

        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Result(
                        config, 1L, 0L, 0L, 0.0, 0.0, 0.0, 0.0, noAverage, noAverage
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Result(
                        config,
                        1L,
                        1L,
                        0L,
                        0.0,
                        0.0,
                        0.0,
                        0.0,
                        noAverage,
                        noAverage
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new MM1Result(
                        config,
                        0L,
                        0L,
                        -1L,
                        0.0,
                        0.0,
                        0.0,
                        0.0,
                        noAverage,
                        noAverage
                )
        );
    }

    private static MM1Config config(
            double arrivalRate,
            double serviceRate,
            double warmUp,
            double measurement,
            long seed
    ) {
        return new MM1Config(
                arrivalRate,
                serviceRate,
                new SimDuration(warmUp),
                new SimDuration(measurement),
                seed
        );
    }
}
