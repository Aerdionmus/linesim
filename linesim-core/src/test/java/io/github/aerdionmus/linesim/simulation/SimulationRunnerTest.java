package io.github.aerdionmus.linesim.simulation;

import io.github.aerdionmus.linesim.engine.SimDuration;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Config;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Result;
import io.github.aerdionmus.linesim.queueing.mm1.MM1Simulator;
import io.github.aerdionmus.linesim.queueing.mmc.MMcConfig;
import io.github.aerdionmus.linesim.queueing.mmc.MMcResult;
import io.github.aerdionmus.linesim.queueing.mmc.MMcSimulator;
import io.github.aerdionmus.linesim.queueing.mm1k.MM1KConfig;
import io.github.aerdionmus.linesim.queueing.mm1k.MM1KResult;
import io.github.aerdionmus.linesim.queueing.mm1k.MM1KSimulator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class SimulationRunnerTest {

    @Test
    void typedRunnersPreserveConcreteResultsAndSimulatorApis() {
        MM1Config mm1Config = new MM1Config(
                0.8, 1.2, new SimDuration(0.0), new SimDuration(2.0), 41L
        );
        MMcConfig mmcConfig = new MMcConfig(
                0.8, 1.2, 2, new SimDuration(0.0), new SimDuration(2.0), 42L
        );
        MM1KConfig mm1kConfig = new MM1KConfig(
                0.8, 1.2, 3, new SimDuration(0.0), new SimDuration(2.0), 43L
        );

        MM1Simulator mm1Simulator = new MM1Simulator(mm1Config);
        MMcSimulator mmcSimulator = new MMcSimulator(mmcConfig);
        MM1KSimulator mm1kSimulator = new MM1KSimulator(mm1kConfig);
        SimulationRunner<MM1Result> mm1Runner = mm1Simulator;
        SimulationRunner<MMcResult> mmcRunner = mmcSimulator;
        SimulationRunner<MM1KResult> mm1kRunner = mm1kSimulator;

        MM1Result mm1ThroughRunner = mm1Runner.run();
        MMcResult mmcThroughRunner = mmcRunner.run();
        MM1KResult mm1kThroughRunner = mm1kRunner.run();

        assertInstanceOf(MM1Result.class, mm1ThroughRunner);
        assertInstanceOf(MMcResult.class, mmcThroughRunner);
        assertInstanceOf(MM1KResult.class, mm1kThroughRunner);
        assertEquals(mm1ThroughRunner, mm1Simulator.run());
        assertEquals(mmcThroughRunner, mmcSimulator.run());
        assertEquals(mm1kThroughRunner, mm1kSimulator.run());
    }

    @Test
    void heterogeneousRunnersCanAllBeExecuted() {
        List<SimulationRunner<?>> runners = List.of(
                new MM1Simulator(new MM1Config(
                        0.8, 1.2, new SimDuration(0.0), new SimDuration(2.0), 51L
                )),
                new MMcSimulator(new MMcConfig(
                        0.8, 1.2, 2, new SimDuration(0.0), new SimDuration(2.0), 52L
                )),
                new MM1KSimulator(new MM1KConfig(
                        0.8, 1.2, 3, new SimDuration(0.0), new SimDuration(2.0), 53L
                ))
        );

        List<?> results = runners.stream()
                .map(runner -> runner.run())
                .toList();

        assertEquals(3, results.size());
        assertInstanceOf(MM1Result.class, results.get(0));
        assertInstanceOf(MMcResult.class, results.get(1));
        assertInstanceOf(MM1KResult.class, results.get(2));
    }
}
