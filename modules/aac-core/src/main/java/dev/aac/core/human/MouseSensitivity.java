package dev.aac.core.human;

/** Converts mouse movement to rotation angles using the Minecraft 1.8.9 sensitivity curve. */
public final class MouseSensitivity {
    private MouseSensitivity() {
    }

    /** Returns {@code (s * 0.6 + 0.2)^3 * 8.0} for the clamped sensitivity s. */
    public static double fovScale(float sensitivity) {
        double f = clampSensitivity(sensitivity) * 0.6 + 0.2;
        return f * f * f * 8.0;
    }

    /**
     * Returns {@code fovScale(sensitivity) * max(1, guiScale) * 0.15} degrees per pixel.
     * The factor 0.15 converts scaled mouse movement to degrees of rotation.
     */
    public static double degreesPerPixel(float sensitivity, int guiScale) {
        return fovScale(sensitivity) * Math.max(1, guiScale) * 0.15;
    }

    /** Returns the signed pixel distance for the given angle without rounding. */
    public static double pixelsForAngle(float sensitivity, int guiScale, double degrees) {
        return degrees / degreesPerPixel(sensitivity, guiScale);
    }

    /** Clamps sensitivity to [0, 1], treating NaN as zero. */
    public static float clampSensitivity(float s) {
        return Float.isNaN(s) ? 0.0f : Math.max(0.0f, Math.min(1.0f, s));
    }
}
