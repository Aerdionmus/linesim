package io.github.aerdionmus.linesim.engine;

import java.util.Objects;

record ScheduledEvent(SimTime time, long sequence, SimulationEvent callback) {

    ScheduledEvent {
        Objects.requireNonNull(time, "time");
        Objects.requireNonNull(callback, "callback");
        if (sequence < 0) {
            throw new IllegalArgumentException("Insertion sequence must be non-negative");
        }
    }
}
