package dev.aac.core.modules;

import java.util.List;

/** Selects the candidate closest to the player's view direction. */
public final class AimTargetSelector {
    private static final double DIRECTION_EPSILON = 1.0e-9;

    private AimTargetSelector() {
    }

    /** A target candidate with position and filtering metadata. */
    public static final class Candidate {
        public final String name;
        public final double x;
        public final double y;
        public final double z;
        public final double health;
        public final boolean player;
        public final boolean friend;

        public Candidate(String name, double x, double y, double z, double health,
                         boolean player, boolean friend) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.z = z;
            this.health = health;
            this.player = player;
            this.friend = friend;
        }
    }

    /** Returns the closest candidate by view angle, or null when none is eligible. */
    public static Candidate best(double eyeX, double eyeY, double eyeZ, float yaw, float pitch,
                                 List<Candidate> candidates, double maxDistance,
                                 double fovDegrees, boolean playersOnly,
                                 boolean ignoreFriends) {
        if (candidates == null || candidates.isEmpty() || fovDegrees <= 0.0
                || Double.isNaN(maxDistance) || Double.isNaN(fovDegrees)) {
            return null;
        }

        Candidate best = null;
        double bestError = Double.POSITIVE_INFINITY;
        for (Candidate candidate : candidates) {
            if (candidate == null || (playersOnly && !candidate.player)
                    || (ignoreFriends && candidate.friend)) {
                continue;
            }

            double dx = candidate.x - eyeX;
            double dy = candidate.y - eyeY;
            double dz = candidate.z - eyeZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance > maxDistance) {
                continue;
            }

            double horizontal = Math.sqrt(dx * dx + dz * dz);
            double error = angleError(dx, dy, dz, horizontal, yaw, pitch);
            if (error <= fovDegrees && error < bestError) {
                best = candidate;
                bestError = error;
            }
        }
        return best;
    }

    private static double angleError(double dx, double dy, double dz, double horizontal,
                                     float yaw, float pitch) {
        if (horizontal < DIRECTION_EPSILON && Math.abs(dy) < DIRECTION_EPSILON) {
            return 0.0;
        }

        double targetYaw = normalizeYaw(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        double targetPitch = -Math.toDegrees(Math.atan2(dy, horizontal));
        double yawError = wrapDegrees((double) yaw - targetYaw);
        return Math.hypot(yawError, (double) pitch - targetPitch);
    }

    private static double normalizeYaw(double angle) {
        return wrapDegrees(angle);
    }

    private static double wrapDegrees(double angle) {
        while (angle <= -180.0) {
            angle += 360.0;
        }
        while (angle > 180.0) {
            angle -= 360.0;
        }
        return angle;
    }
}
