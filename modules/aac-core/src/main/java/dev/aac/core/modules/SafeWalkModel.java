package dev.aac.core.modules;

/** Predicts whether the player would walk over an unsupported block. */
public final class SafeWalkModel {
    private SafeWalkModel() {
    }

    /** Supplies block solidity without requiring a game world. */
    @FunctionalInterface
    public interface SolidCheck {
        boolean isSolid(int blockX, int blockY, int blockZ);
    }

    /**
     * Returns true if the block one level below the projected feet is empty.
     * Yaw is in degrees, with zero facing +Z and 90 facing -X. For yaw angle a,
     * the block coordinates are floor(x - sin(a) * lookAhead), floor(y) - 1,
     * and floor(z + cos(a) * lookAhead). A null check returns false.
     */
    public static boolean isEdge(double x, double y, double z, float yaw, double lookAhead,
                                 SolidCheck check) {
        if (check == null || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Double.isFinite(lookAhead) || lookAhead < 0.0) {
            return false;
        }
        // Remove full turns before rounding to radians so equivalent yaws sample the same block.
        double heading = Math.IEEEremainder(yaw, 360.0);
        double radians = Math.toRadians(heading);
        // Keep the perpendicular component exactly zero at cardinal block boundaries.
        double dx = heading % 180 == 0 ? 0.0 : -Math.sin(radians);
        double dz = Math.abs(heading) == 90 ? 0.0 : Math.cos(radians);
        int blockX = (int) Math.floor(x + dx * lookAhead);
        int blockY = (int) Math.floor(y) - 1;
        int blockZ = (int) Math.floor(z + dz * lookAhead);
        return !check.isSolid(blockX, blockY, blockZ);
    }

    /** Returns true only when the player is grounded and facing an edge. */
    public static boolean shouldSneak(boolean onGround, double x, double y, double z, float yaw,
                                      double lookAhead, SolidCheck check) {
        return onGround && isEdge(x, y, z, yaw, lookAhead, check);
    }
}
