package io.github.aerdionmus.linesim.simulation;

/**
 * Executes one simulation and returns its model-specific result.
 *
 * @param <R> concrete result type produced by the simulation
 */
@FunctionalInterface
public interface SimulationRunner<R> {

    /**
     * Runs the simulation.
     *
     * @return the result produced by this simulation
     */
    R run();
}
