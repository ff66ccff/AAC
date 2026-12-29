package dev.aac.core.modules.render;

/** Resolves the field of view from player movement state and viewport geometry. */
public final class FovModel {
    private float baseFov = 70.0f;
    private float sprintBonus = 10.0f;
    private float speedBonusFactor = 0.0f;

    /** Sets the base field of view, clamped to [30, 110]. */
    public void setBaseFov(float f) {
        baseFov = clamp(f, 30.0f, 110.0f);
    }

    /** Sets the sprint field of view bonus, clamped to [0, 30]. */
    public void setSprintBonus(float f) {
        sprintBonus = clamp(f, 0.0f, 30.0f);
    }

    /** Resolves the field of view for the current movement state. */
    public float resolve(boolean sprinting, boolean sneaking, float speedPercent) {
        float result = baseFov;
        if (sprinting) {
            result += sprintBonus;
        }
        if (sneaking) {
            result -= sprintBonus * 0.5f;
        }
        result += clamp(speedPercent, 0.0f, 1.0f) * speedBonusFactor;
        return clamp(result, 30.0f, 130.0f);
    }

    /** Normalizes a configured field of view to [30, 110]. */
    public float normalizeFovSetting(float raw) {
        return clamp(raw, 30.0f, 110.0f);
    }

    /** Converts a vertical field of view to horizontal degrees for the given aspect ratio. */
    public double horizontalFovDegrees(float verticalFov, double aspect) {
        if (Float.isNaN(verticalFov) || Double.isNaN(aspect)) {
            return verticalFov;
        }
        double vertical = clamp((double) verticalFov, 30.0, 130.0);
        double ratio = clamp(aspect, 0.1, 10.0);
        double radians = Math.toRadians(vertical);
        return Math.toDegrees(2.0 * Math.atan(Math.tan(radians * 0.5) * ratio));
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return value < min ? min : (value > max ? max : value);
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }
}
