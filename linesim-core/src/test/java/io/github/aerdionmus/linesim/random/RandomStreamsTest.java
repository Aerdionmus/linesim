package io.github.aerdionmus.linesim.random;

import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class RandomStreamsTest {

    @Test
    void identicalSeedsReproduceArrivalSequence() {
        RandomStreams first = new RandomStreams(12345L);
        RandomStreams second = new RandomStreams(12345L);

        assertArrayEquals(sequence(first.arrival(), 20), sequence(second.arrival(), 20));
    }

    @Test
    void identicalSeedsReproduceServiceSequence() {
        RandomStreams first = new RandomStreams(67890L);
        RandomStreams second = new RandomStreams(67890L);

        assertArrayEquals(sequence(first.service(), 20), sequence(second.service(), 20));
    }

    @Test
    void supportsExtremeLongSeedsDeterministically() {
        for (long seed : new long[]{Long.MIN_VALUE, Long.MAX_VALUE}) {
            RandomStreams first = new RandomStreams(seed);
            RandomStreams second = new RandomStreams(seed);

            assertArrayEquals(sequence(first.arrival(), 20), sequence(second.arrival(), 20));
            assertArrayEquals(sequence(first.service(), 20), sequence(second.service(), 20));
        }
    }

    @Test
    void arrivalAndServiceStreamsProduceDistinctSequences() {
        RandomStreams streams = new RandomStreams(24680L);

        assertFalse(java.util.Arrays.equals(
                sequence(streams.arrival(), 20),
                sequence(streams.service(), 20)
        ));
    }

    @Test
    void consumingArrivalDoesNotAlterServiceSequence() {
        RandomStreams baseline = new RandomStreams(13579L);
        RandomStreams consumed = new RandomStreams(13579L);
        for (int i = 0; i < 1_000; i++) {
            consumed.arrival().nextLong();
        }

        assertArrayEquals(
                sequence(baseline.service(), 20),
                sequence(consumed.service(), 20)
        );
    }

    @Test
    void consumingServiceDoesNotAlterArrivalSequence() {
        RandomStreams baseline = new RandomStreams(97531L);
        RandomStreams consumed = new RandomStreams(97531L);
        for (int i = 0; i < 1_000; i++) {
            consumed.service().nextLong();
        }

        assertArrayEquals(
                sequence(baseline.arrival(), 20),
                sequence(consumed.arrival(), 20)
        );
    }

    private static long[] sequence(RandomGenerator generator, int size) {
        long[] values = new long[size];
        for (int i = 0; i < size; i++) {
            values[i] = generator.nextLong();
        }
        return values;
    }
}
