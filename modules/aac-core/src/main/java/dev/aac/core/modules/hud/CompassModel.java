package dev.aac.core.modules.hud;

/** Provides compass direction, heading, and marker calculations. */
public final class CompassModel {
    private CompassModel() {
    }

    /** Returns the nearest of the eight cardinal directions for a yaw. */
    public static String cardinal(float yaw) {
        return HudFormats.direction(yaw);
    }

    /** Returns the target yaw relative to the player in the range (-180, 180]. */
    public static float relativeYaw(float playerYaw, float targetYaw) {
        if (Float.isNaN(playerYaw) || Float.isInfinite(playerYaw)
                || Float.isNaN(targetYaw) || Float.isInfinite(targetYaw)) {
            return 0.0f;
        }
        double difference = (double) targetYaw - (double) playerYaw;
        double normalized = difference % 360.0D;
        if (normalized <= -180.0D) {
            normalized += 360.0D;
        } else if (normalized > 180.0D) {
            normalized -= 360.0D;
        }
        return (float) normalized;
    }

    /** Returns the marker x offset as a one-element array, clamped to the compass width. */
    public static float[] markerPosition(float playerYaw, float targetYaw, float width) {
        if (Float.isNaN(width) || Float.isInfinite(width) || width <= 0.0f) {
            return new float[] {0.0f};
        }
        float relative = relativeYaw(playerYaw, targetYaw);
        double rawDifference = (double) targetYaw - (double) playerYaw;
        double signedHalfTurn = rawDifference % 360.0D;
        if (relative == 180.0f && signedHalfTurn == -180.0D) {
            relative = -180.0f;
        }
        double position = ((double) relative + 180.0D) / 360.0D * (double) width;
        position = HudFormats.clamp(position, 0.0D, (double) width);
        return new float[] {(float) position};
    }

    /** Returns a heading label with its normalized, rounded yaw in degrees. */
    public static String header(float yaw) {
        float normalized = relativeYaw(0.0f, yaw);
        return "Facing " + cardinal(yaw) + " (" + Math.round(normalized) + ")";
    }
}
