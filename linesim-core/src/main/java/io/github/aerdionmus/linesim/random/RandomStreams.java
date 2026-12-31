package io.github.aerdionmus.linesim.random;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Owns separate deterministic random generators for arrival and service processes.
 *
 * <p>For a given master seed, arrival is split first and service second from the same
 * {@link SplittableRandom}. Each accessor returns its owned mutable generator. These streams
 * are intended for single-threaded simulation use; reproducible experiments require consuming
 * each stream consistently.</p>
 */
public final class RandomStreams {

    private final SplittableRandom arrival;
    private final SplittableRandom service;

    /**
     * Creates deterministic arrival and service streams from a master seed.
     *
     * @param masterSeed seed used to derive both streams; every {@code long} value is supported
     */
    public RandomStreams(long masterSeed) {
        SplittableRandom master = new SplittableRandom(masterSeed);
        arrival = master.split();
        service = master.split();
    }

    /**
     * Returns the owned arrival random stream.
     *
     * @return the arrival stream
     */
    public RandomGenerator arrival() {
        return arrival;
    }

    /**
     * Returns the owned service random stream.
     *
     * @return the service stream
     */
    public RandomGenerator service() {
        return service;
    }
}
