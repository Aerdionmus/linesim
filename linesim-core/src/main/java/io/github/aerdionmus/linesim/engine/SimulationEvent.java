package io.github.aerdionmus.linesim.engine;

/**
 * A callback executed by a discrete-event simulation.
 */
@FunctionalInterface
public interface SimulationEvent {

    /**
     * Executes this event.
     *
     * @param simulation the simulation in which the event is executing
     */
    void execute(DiscreteEventSimulation simulation);
}
