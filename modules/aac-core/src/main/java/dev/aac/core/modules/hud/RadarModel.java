package dev.aac.core.modules.hud;

/** Converts world coordinates into normalized radar blip data. */
public final class RadarModel {
    private RadarModel() {
    }

    /** Creates a blip when the target is within the supplied horizontal range. */
    public static Blip blip(String name, double playerX, double playerY, double playerZ,
                            float playerYaw, double x, double y, double z, double maxRange,
                            boolean player) {
        if (!finite(playerX) || !finite(playerY) || !finite(playerZ)
                || !finite(x) || !finite(y) || !finite(z)
                || !finite(playerYaw) || !finite(maxRange) || maxRange <= 0.0) {
            return null;
        }
        double dx = x - playerX;
        double dz = z - playerZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > maxRange) {
            return null;
        }
        double angle = Math.toDegrees(Math.atan2(dx, dz)) - playerYaw;
        angle = normalizeAngle(angle);
        double normalizedDistance = distance / maxRange;
        return new Blip(name, distance, angle, player, normalizedDistance);
    }

    /** Maps a blip into radar circle coordinates, with forward pointing upward. */
    public static float[] blipPosition(Blip blip, float centerX, float centerY, float radius) {
        if (blip == null) {
            return null;
        }
        double normalized = clamp(blip.normalizedDistance, 0.0, 1.0);
        double angle = Math.toRadians(blip.angleDeg);
        double safeRadius = finite(radius) ? Math.max(0.0, radius) : 0.0;
        float x = (float) (centerX + Math.sin(angle) * safeRadius * normalized);
        float y = (float) (centerY - Math.cos(angle) * safeRadius * normalized);
        return new float[] {x, y};
    }

    private static double normalizeAngle(double angle) {
        while (angle <= -180.0) {
            angle += 360.0;
        }
        while (angle > 180.0) {
            angle -= 360.0;
        }
        return angle;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    /** Immutable radar data for one world object. */
    public static final class Blip {
        public final String name;
        public final double distance;
        public final double angleDeg;
        public final boolean player;
        public final double normalizedDistance;

        private Blip(String name, double distance, double angleDeg, boolean player,
                     double normalizedDistance) {
            this.name = name;
            this.distance = distance;
            this.angleDeg = angleDeg;
            this.player = player;
            this.normalizedDistance = normalizedDistance;
        }
    }
}
