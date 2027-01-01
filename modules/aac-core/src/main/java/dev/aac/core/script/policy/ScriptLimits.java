package dev.aac.core.script.policy;

import java.util.Objects;

/**
 * Immutable bounds for one session. Input is per call, output is cumulative.
 * Lengths count UTF-16 code units. Zero is a real bound, never unlimited.
 */
public final class ScriptLimits {
    private final int maxCalls;
    private final int maxInputLength;
    private final long timeoutMillis;
    private final int maxOutputLength;

    public ScriptLimits(int maxCalls, int maxInputLength, long timeoutMillis, int maxOutputLength) {
        if (maxCalls < 0 || maxInputLength < 0 || timeoutMillis < 0 || maxOutputLength < 0) {
            throw new IllegalArgumentException("Negative script limit");
        }
        this.maxCalls = maxCalls;
        this.maxInputLength = maxInputLength;
        this.timeoutMillis = timeoutMillis;
        this.maxOutputLength = maxOutputLength;
    }

    public int maxCalls() {
        return maxCalls;
    }

    public int maxInputLength() {
        return maxInputLength;
    }

    public long timeoutMillis() {
        return timeoutMillis;
    }

    public int maxOutputLength() {
        return maxOutputLength;
    }

    ScriptLimits intersect(ScriptLimits other) {
        return new ScriptLimits(
                Math.min(maxCalls, other.maxCalls),
                Math.min(maxInputLength, other.maxInputLength),
                Math.min(timeoutMillis, other.timeoutMillis),
                Math.min(maxOutputLength, other.maxOutputLength));
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof ScriptLimits)) {
            return false;
        }
        ScriptLimits other = (ScriptLimits) obj;
        return maxCalls == other.maxCalls && maxInputLength == other.maxInputLength
                && timeoutMillis == other.timeoutMillis && maxOutputLength == other.maxOutputLength;
    }

    @Override
    public int hashCode() {
        return Objects.hash(maxCalls, maxInputLength, timeoutMillis, maxOutputLength);
    }
}
