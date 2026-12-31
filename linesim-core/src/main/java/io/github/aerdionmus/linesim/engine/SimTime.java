package io.github.aerdionmus.linesim.engine;

import java.util.Objects;

/**
 * An immutable, non-negative simulation timestamp.
 *
 * <p>All values use the same caller-defined unit.</p>
 */
public final class SimTime implements Comparable<SimTime> {

    /** The zero simulation timestamp. */
    public static final SimTime ZERO = new SimTime(0.0);

    private final double value;

    /**
     * Creates a simulation timestamp.
     *
     * @param value the timestamp value
     * @throws IllegalArgumentException if the value is negative or non-finite
     */
    public SimTime(double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("Simulation time must be finite and non-negative");
        }
        this.value = value == 0.0 ? 0.0 : value;
    }

    /**
     * Returns the numerical timestamp value.
     *
     * @return the timestamp value
     */
    public double value() {
        return value;
    }

    /**
     * Adds a duration to this timestamp.
     *
     * @param duration the duration to add
     * @return the resulting timestamp
     * @throws NullPointerException if {@code duration} is null
     * @throws IllegalArgumentException if the result overflows or a positive duration cannot
     *     advance this timestamp at double precision
     */
    public SimTime plus(SimDuration duration) {
        Objects.requireNonNull(duration, "duration");
        double result = value + duration.value();
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("Adding duration overflows simulation time");
        }
        if (duration.value() > 0.0 && result == value) {
            throw new IllegalArgumentException(
                    "Positive duration is too small to advance simulation time at this timestamp"
            );
        }
        return new SimTime(result);
    }

    /**
     * Compares this timestamp with another timestamp.
     *
     * @param other the timestamp to compare
     * @return a negative value, zero, or a positive value as this timestamp is less than,
     * equal to, or greater than {@code other}
     */
    @Override
    public int compareTo(SimTime other) {
        Objects.requireNonNull(other, "other");
        return Double.compare(value, other.value);
    }

    /**
     * Compares timestamps by their normalized numerical values.
     *
     * @param other the object to compare
     * @return {@code true} if the object is an equal timestamp
     */
    @Override
    public boolean equals(Object other) {
        return this == other
                || other instanceof SimTime simTime
                && Double.compare(value, simTime.value) == 0;
    }

    /**
     * Returns the hash code for this timestamp.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Double.hashCode(value);
    }

    /**
     * Returns this timestamp's numerical value as text.
     *
     * @return the timestamp value
     */
    @Override
    public String toString() {
        return Double.toString(value);
    }
}
