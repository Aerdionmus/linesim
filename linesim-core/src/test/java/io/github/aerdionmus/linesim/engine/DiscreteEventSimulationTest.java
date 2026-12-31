package io.github.aerdionmus.linesim.engine;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DiscreteEventSimulationTest {

    @Test
    void clockStartsAtZeroAndCannotMoveBackwards() {
        SimulationClock clock = new SimulationClock();

        assertEquals(SimTime.ZERO, clock.currentTime());
        clock.advanceTo(new SimTime(2.0));
        assertEquals(new SimTime(2.0), clock.currentTime());
        assertThrows(
                IllegalArgumentException.class,
                () -> clock.advanceTo(new SimTime(1.0))
        );
        assertEquals(new SimTime(2.0), clock.currentTime());
    }

    @Test
    void schedulesEventsAtAbsoluteAndRelativeTimes() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        List<SimTime> executionTimes = new ArrayList<>();

        simulation.scheduleAt(new SimTime(2.0), current -> {
            executionTimes.add(current.currentTime());
            current.scheduleAfter(new SimDuration(3.0), later ->
                    executionTimes.add(later.currentTime()));
        });

        simulation.run();

        assertEquals(List.of(new SimTime(2.0), new SimTime(5.0)), executionTimes);
        assertEquals(new SimTime(5.0), simulation.currentTime());
    }

    @Test
    void allowsSchedulingAtCurrentTimeAndWithZeroDelay() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        List<String> executionOrder = new ArrayList<>();
        SimTime start = new SimTime(1_000_000_000_000_000.0);

        simulation.scheduleAt(start, current -> {
            executionOrder.add("first");
            current.scheduleAfter(SimDuration.ZERO, ignored ->
                    executionOrder.add("second"));
        });

        simulation.run();

        assertEquals(List.of("first", "second"), executionOrder);
        assertEquals(start, simulation.currentTime());
    }

    @Test
    void scheduleAfterRejectsUnrepresentableDelayWithoutAddingEvent() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        simulation.runUntil(new SimTime(1_000_000_000_000_000.0));

        assertThrows(
                IllegalArgumentException.class,
                () -> simulation.scheduleAfter(new SimDuration(0.001), ignored -> { })
        );
        assertEquals(0, simulation.pendingEventCount());
    }

    @Test
    void rejectsPastAndNullSchedulingArguments() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        simulation.runUntil(new SimTime(2.0));

        assertThrows(
                IllegalArgumentException.class,
                () -> simulation.scheduleAt(new SimTime(1.0), ignored -> { })
        );
        assertThrows(
                NullPointerException.class,
                () -> simulation.scheduleAt(null, ignored -> { })
        );
        assertThrows(
                NullPointerException.class,
                () -> simulation.scheduleAt(SimTime.ZERO, null)
        );
        assertThrows(
                NullPointerException.class,
                () -> simulation.scheduleAfter(null, ignored -> { })
        );
        assertThrows(
                NullPointerException.class,
                () -> simulation.scheduleAfter(SimDuration.ZERO, null)
        );
    }

    @Test
    void executesChronologicallyAndFifoForEqualTimesIncludingNewEvents() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        List<String> executionOrder = new ArrayList<>();

        simulation.scheduleAt(new SimTime(2.0), ignored ->
                executionOrder.add("later"));
        simulation.scheduleAt(new SimTime(1.0), current -> {
            executionOrder.add("first-at-one");
            current.scheduleAt(new SimTime(1.0), nested ->
                    executionOrder.add("new-at-one"));
        });
        simulation.scheduleAt(new SimTime(1.0), ignored ->
                executionOrder.add("second-at-one"));

        simulation.run();

        assertEquals(
                List.of("first-at-one", "second-at-one", "new-at-one", "later"),
                executionOrder
        );
    }

    @Test
    void emptyRunDoesNotAdvanceClockAndRunDrainsQueue() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();

        simulation.run();
        assertEquals(SimTime.ZERO, simulation.currentTime());

        simulation.scheduleAt(new SimTime(4.0), ignored -> { });
        simulation.run();

        assertEquals(new SimTime(4.0), simulation.currentTime());
        assertEquals(0, simulation.pendingEventCount());
    }

    @Test
    void runUntilIncludesHorizonKeepsFutureEventsAndCanResume() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        List<SimTime> executionTimes = new ArrayList<>();

        simulation.scheduleAt(new SimTime(2.0), current -> {
            executionTimes.add(current.currentTime());
            current.scheduleAt(new SimTime(2.0), nested ->
                    executionTimes.add(nested.currentTime()));
        });
        simulation.scheduleAt(new SimTime(3.0), current ->
                executionTimes.add(current.currentTime()));

        simulation.runUntil(new SimTime(2.0));

        assertEquals(List.of(new SimTime(2.0), new SimTime(2.0)), executionTimes);
        assertEquals(new SimTime(2.0), simulation.currentTime());
        assertEquals(1, simulation.pendingEventCount());

        simulation.run();

        assertEquals(new SimTime(3.0), simulation.currentTime());
        assertEquals(0, simulation.pendingEventCount());
    }

    @Test
    void advancesToHorizonWhenNoEventRunsAndRejectsEarlierHorizon() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();

        simulation.runUntil(new SimTime(3.0));
        assertEquals(new SimTime(3.0), simulation.currentTime());
        assertThrows(
                IllegalArgumentException.class,
                () -> simulation.runUntil(new SimTime(2.0))
        );
        simulation.runUntil(new SimTime(3.0));
        assertEquals(new SimTime(3.0), simulation.currentTime());
        assertThrows(
                NullPointerException.class,
                () -> simulation.runUntil(null)
        );
    }

    @Test
    void nestedExecutionIsRejected() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();

        simulation.scheduleAt(SimTime.ZERO, current -> {
            assertThrows(IllegalStateException.class, current::run);
            assertThrows(
                    IllegalStateException.class,
                    () -> current.runUntil(SimTime.ZERO)
            );
        });

        simulation.run();
        assertEquals(0, simulation.pendingEventCount());
    }

    @Test
    void callbackFailurePropagatesAndPreservesRemainingEvents() {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        List<String> executionOrder = new ArrayList<>();

        simulation.scheduleAt(new SimTime(1.0), ignored -> {
            throw new IllegalStateException("callback failed");
        });
        simulation.scheduleAt(new SimTime(2.0), ignored ->
                executionOrder.add("remaining"));

        IllegalStateException failure = assertThrows(
                IllegalStateException.class,
                simulation::run
        );

        assertEquals("callback failed", failure.getMessage());
        assertEquals(new SimTime(1.0), simulation.currentTime());
        assertEquals(1, simulation.pendingEventCount());

        simulation.run();

        assertEquals(List.of("remaining"), executionOrder);
        assertEquals(new SimTime(2.0), simulation.currentTime());
    }

    @Test
    void sequenceCounterOverflowFailsWithoutWrapping() throws ReflectiveOperationException {
        DiscreteEventSimulation simulation = new DiscreteEventSimulation();
        Field sequence = DiscreteEventSimulation.class.getDeclaredField("nextSequence");
        sequence.setAccessible(true);
        sequence.setLong(simulation, Long.MAX_VALUE);

        assertThrows(
                IllegalStateException.class,
                () -> simulation.scheduleAt(SimTime.ZERO, ignored -> { })
        );
        assertEquals(0, simulation.pendingEventCount());
        assertEquals(SimTime.ZERO, simulation.currentTime());
    }
}
