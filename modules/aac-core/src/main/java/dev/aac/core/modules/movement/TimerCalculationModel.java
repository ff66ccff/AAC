package dev.aac.core.modules.movement;

/** Calculates timer-adjusted durations while retaining integer-millisecond remainder. */
public final class TimerCalculationModel {
    private double speed = 1.0;
    private double min = 0.1;
    private double max = 10.0;

    /** Sets the speed multiplier, clamped to the current range. */
    public void setSpeed(double value) {
        double adjusted = Double.isNaN(value) ? 1.0 : value;
        speed = clamp(adjusted, min, max);
    }

    /** Returns the current speed multiplier. */
    public double speed() {
        return speed;
    }

    /** Sets the allowed speed range, clamped to [0.1, 20.0]. */
    public void setRange(double minimum, double maximum) {
        double low = clamp(minimum, 0.1, 20.0);
        double high = clamp(maximum, 0.1, 20.0);
        if (low > high) {
            double swap = low;
            low = high;
            high = swap;
        }
        min = low;
        max = high;
        speed = clamp(speed, min, max);
    }

    /** Returns the adjusted duration, or the base duration for invalid inputs. */
    public int adjustedMillis(int baseMillis, int accumulatedRemainder) {
        return adjust(baseMillis, accumulatedRemainder)[0];
    }

    /** Returns the adjusted duration and remainder as {duration, remainder}. */
    public int[] adjust(int baseMillis, int remainder) {
        if (speed <= 0.0 || baseMillis <= 0) {
            return new int[] {baseMillis, remainder};
        }
        double total = (double) baseMillis + remainder;
        int adjusted = (int) (total / speed);
        int newRemainder = (int) (total - adjusted * speed);
        if (newRemainder < 0) {
            newRemainder = 0;
        }
        return new int[] {Math.max(0, adjusted), newRemainder};
    }

    private static double clamp(double value, double low, double high) {
        if (Double.isNaN(value)) {
            return low;
        }
        return Math.max(low, Math.min(high, value));
    }
}
