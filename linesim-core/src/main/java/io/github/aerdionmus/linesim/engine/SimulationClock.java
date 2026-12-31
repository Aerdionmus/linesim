package io.github.aerdionmus.linesim.engine;

import java.util.Objects;

final class SimulationClock {

    private SimTime currentTime = SimTime.ZERO;

    SimTime currentTime() {
        return currentTime;
    }

    void advanceTo(SimTime time) {
        Objects.requireNonNull(time, "time");
        if (time.compareTo(currentTime) < 0) {
            throw new IllegalArgumentException("Simulation clock cannot move backwards");
        }
        currentTime = time;
    }
}
