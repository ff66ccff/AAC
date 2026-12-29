package dev.aac.core.modules.combat;

import dev.aac.core.modules.render.AngleMathModel;

/** Stateless helpers for converting target positions to Minecraft look angles. */
public final class AimAngleModel {
    private AimAngleModel() {
    }

    /** Returns the yaw and pitch pointing from the eye position to the target position. */
    public static double[] anglesTo(double eyeX, double eyeY, double eyeZ,
                                    double targetX, double targetY, double targetZ) {
        double dx = targetX - eyeX;
        double dy = targetY - eyeY;
        double dz = targetZ - eyeZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
            return new double[] {0.0, 0.0};
        }
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, horizontal));
        return new double[] {yaw, pitch};
    }

    /** Returns the spherical angle in degrees between two yaw and pitch directions. */
    public static double angleTo(double fromYaw, double fromPitch, double toYaw, double toPitch) {
        double yawDelta = Math.toRadians(AngleMathModel.shortestDelta(fromYaw, toYaw));
        double fromPitchRadians = Math.toRadians(fromPitch);
        double toPitchRadians = Math.toRadians(toPitch);
        double cosine = Math.sin(fromPitchRadians) * Math.sin(toPitchRadians)
                + Math.cos(fromPitchRadians) * Math.cos(toPitchRadians) * Math.cos(yawDelta);
        cosine = Math.max(-1.0, Math.min(1.0, cosine));
        return Math.toDegrees(Math.acos(cosine));
    }

    /** Returns whether the target direction is inside the given full field of view. */
    public static boolean inFov(double fromYaw, double fromPitch, double toYaw, double toPitch,
                                double fovDegrees) {
        if (fovDegrees <= 0.0) {
            return false;
        }
        if (fovDegrees >= 360.0) {
            return true;
        }
        return angleTo(fromYaw, fromPitch, toYaw, toPitch) <= fovDegrees / 2.0;
    }
}
