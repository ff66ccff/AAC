package dev.aac.core.modules.render;

/** Selects an attack target from the current view without changing the view. */
public final class SilentAuraModel {
    private SilentAuraModel() {
    }

    /** Immutable candidate target data used by the pure selection logic. */
    public static final class Target {
        public final String name;
        public final double x;
        public final double y;
        public final double z;
        public final double health;
        public final boolean player;

        public Target(String name, double x, double y, double z, double health, boolean player) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.health = health;
            this.player = player;
        }
    }

    /** Returns the nearest target inside range and the view angle, or null when none qualifies. */
    public static Target pick(Target[] targets, double eyeX, double eyeY, double eyeZ,
                              float yaw, float pitch, double range, double fovDegrees) {
        if (targets == null || targets.length == 0 || range <= 0.0 || fovDegrees <= 0.0) {
            return null;
        }

        Target nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Target target : targets) {
            if (target == null) {
                continue;
            }

            double dx = target.x - eyeX;
            double dy = target.y - eyeY;
            double dz = target.z - eyeZ;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            double distance = Math.sqrt(horizontal * horizontal + dy * dy);
            if (!(distance <= range)) {
                continue;
            }

            double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            double targetPitch = -Math.toDegrees(Math.atan2(dy, horizontal));
            double yawError = wrapDegrees(yaw - targetYaw);
            double pitchError = pitch - targetPitch;
            double angleError = Math.hypot(yawError, pitchError);
            if (angleError <= fovDegrees && distance < nearestDistance) {
                nearest = target;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /** Returns whether a selected target can be attacked at the supplied distance. */
    public static boolean shouldAttack(Target target, double distance, double range) {
        return target != null && distance > 0.0 && distance <= range;
    }

    private static double wrapDegrees(double angle) {
        double wrapped = angle % 360.0;
        if (wrapped <= -180.0) {
            wrapped += 360.0;
        } else if (wrapped > 180.0) {
            wrapped -= 360.0;
        }
        return wrapped;
    }
}
