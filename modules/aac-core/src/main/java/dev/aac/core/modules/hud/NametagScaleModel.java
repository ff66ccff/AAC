package dev.aac.core.modules.hud;

/** Calculates name tag scale and opacity from entity distance. */
public final class NametagScaleModel {
    private double minScale = 0.5;
    private double maxScale = 1.5;
    private double nearDistance = 4.0;
    private double farDistance = 32.0;

    /** Sets the scale range, clamping values and ordering the endpoints. */
    public void setRange(double min, double max) {
        double low = clamp(min, 0.1, 4.0);
        double high = clamp(max, 0.1, 4.0);
        if (low > high) {
            double swap = low;
            low = high;
            high = swap;
        }
        minScale = low;
        maxScale = high;
    }

    /** Sets the distance range, clamping values and ordering the endpoints. */
    public void setDistances(double near, double far) {
        double low = clamp(near, 0.5, 128.0);
        double high = clamp(far, 0.5, 128.0);
        if (low > high) {
            double swap = low;
            low = high;
            high = swap;
        }
        nearDistance = low;
        farDistance = high;
    }

    /** Returns a linearly interpolated scale for the given distance. */
    public float scale(double distance) {
        double value = normalizedDistance(distance);
        if (value <= nearDistance) {
            return (float) maxScale;
        }
        if (value >= farDistance) {
            return (float) minScale;
        }
        double progress = (value - nearDistance) / (farDistance - nearDistance);
        return (float) (maxScale + (minScale - maxScale) * progress);
    }

    /** Returns opacity from 0 to 255 using the supplied far fade interval. */
    public int alpha(double distance, int farFadeStart, int farFadeEnd) {
        double value = normalizedDistance(distance);
        if (farFadeEnd <= farFadeStart) {
            return value <= farFadeStart ? 255 : 0;
        }
        if (value <= farFadeStart) {
            return 255;
        }
        if (value >= farFadeEnd) {
            return 0;
        }
        double progress = (value - farFadeStart)
                / ((double) farFadeEnd - (double) farFadeStart);
        int result = (int) Math.round(255.0 * (1.0 - progress));
        return result < 0 ? 0 : (result > 255 ? 255 : result);
    }

    private static double normalizedDistance(double distance) {
        return Double.isNaN(distance) || distance < 0.0 ? 0.0 : distance;
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return value < min ? min : (value > max ? max : value);
    }
}
