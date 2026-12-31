package io.github.aerdionmus.linesim.engine;

/**
 * An immutable, non-negative simulation duration.
 *
 * <p>All values use the same caller-defined unit.</p>
 */
public final class SimDuration {

    /** The zero simulation duration. */
    public static final SimDuration ZERO = new SimDuration(0.0);

    private final double value;

    /**
     * Creates a simulation duration.
     *
     * @param value the duration value
     * @throws IllegalArgumentException if the value is negative or non-finite
     */
    public SimDuration(double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("Simulation duration must be finite and non-negative");
        }
        this.value = value == 0.0 ? 0.0 : value;
    }

    /**
     * Returns the numerical duration value.
     *
     * @return the duration value
     */
    public double value() {
        return value;
    }

    /**
     * Compares durations by their normalized numerical values.
     *
     * @param other the object to compare
     * @return {@code true} if the object is an equal duration
     */
    @Override
    public boolean equals(Object other) {
        return this == other
                || other instanceof SimDuration duration
                && Double.compare(value, duration.value) == 0;
    }

    /**
     * Returns the hash code for this duration.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Double.hashCode(value);
    }

    /**
     * Returns this duration's numerical value as text.
     *
     * @return the duration value
     */
    @Override
    public String toString() {
        return Double.toString(value);
    }
}
