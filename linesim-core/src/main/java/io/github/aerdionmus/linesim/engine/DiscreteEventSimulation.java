package io.github.aerdionmus.linesim.engine;

import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * A deterministic discrete-event simulation controller.
 *
 * <p>Events execute in timestamp order, with insertion order breaking timestamp ties.</p>
 */
public final class DiscreteEventSimulation {

    private final PriorityQueue<ScheduledEvent> events = new PriorityQueue<>(
            Comparator.comparing(ScheduledEvent::time)
                    .thenComparingLong(ScheduledEvent::sequence)
    );
    private final SimulationClock clock = new SimulationClock();
    private long nextSequence;
    private boolean executing;

    /**
     * Creates an empty simulation at time zero.
     */
    public DiscreteEventSimulation() {
    }

    /**
     * Returns the current simulation time.
     *
     * @return the current simulation time
     */
    public SimTime currentTime() {
        return clock.currentTime();
    }

    /**
     * Returns the number of events waiting to execute.
     *
     * @return the pending event count
     */
    public int pendingEventCount() {
        return events.size();
    }

    /**
     * Schedules an event at an absolute simulation time.
     *
     * @param time the event's timestamp
     * @param event the callback to execute
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if {@code time} is earlier than the current time
     * @throws IllegalStateException if the insertion sequence is exhausted
     */
    public void scheduleAt(SimTime time, SimulationEvent event) {
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(event, "event");
        if (time.compareTo(clock.currentTime()) < 0) {
            throw new IllegalArgumentException("Cannot schedule an event in the past");
        }
        if (nextSequence == Long.MAX_VALUE) {
            throw new IllegalStateException("Event insertion sequence exhausted");
        }

        events.add(new ScheduledEvent(time, nextSequence, event));
        nextSequence++;
    }

    /**
     * Schedules an event relative to the current simulation time.
     *
     * @param delay the non-negative delay
     * @param event the callback to execute
     * @throws NullPointerException if either argument is null
     * @throws IllegalArgumentException if adding {@code delay} overflows simulation time
     * @throws IllegalStateException if the insertion sequence is exhausted
     */
    public void scheduleAfter(SimDuration delay, SimulationEvent event) {
        Objects.requireNonNull(delay, "delay");
        Objects.requireNonNull(event, "event");
        scheduleAt(clock.currentTime().plus(delay), event);
    }

    /**
     * Executes events until the queue is empty.
     *
     * <p>The clock remains at the last executed event time when the queue becomes empty.</p>
     *
     * @throws IllegalStateException if execution is already in progress
     */
    public void run() {
        beginExecution();
        try {
            while (!events.isEmpty()) {
                executeNextEvent();
            }
        } finally {
            executing = false;
        }
    }

    /**
     * Executes events at or before the given horizon.
     *
     * <p>After successful execution, the clock advances to the horizon, even if no event
     * occurs there. Events after the horizon remain queued.</p>
     *
     * @param horizon the inclusive time horizon
     * @throws NullPointerException if {@code horizon} is null
     * @throws IllegalArgumentException if {@code horizon} is earlier than the current time
     * @throws IllegalStateException if execution is already in progress
     */
    public void runUntil(SimTime horizon) {
        Objects.requireNonNull(horizon, "horizon");
        beginExecution();
        try {
            if (horizon.compareTo(clock.currentTime()) < 0) {
                throw new IllegalArgumentException(
                        "Run horizon cannot be earlier than current time"
                );
            }
            while (!events.isEmpty() && events.peek().time().compareTo(horizon) <= 0) {
                executeNextEvent();
            }
            clock.advanceTo(horizon);
        } finally {
            executing = false;
        }
    }

    private void beginExecution() {
        if (executing) {
            throw new IllegalStateException("Simulation execution is already in progress");
        }
        executing = true;
    }

    private void executeNextEvent() {
        ScheduledEvent scheduledEvent = events.remove();
        clock.advanceTo(scheduledEvent.time());
        scheduledEvent.callback().execute(this);
    }
}
