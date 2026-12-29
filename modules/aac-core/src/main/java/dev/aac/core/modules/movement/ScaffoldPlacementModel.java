package dev.aac.core.modules.movement;

/** Pure helpers for scaffold placement coordinates and player yaw. */
public final class ScaffoldPlacementModel {
    private ScaffoldPlacementModel() {
    }

    /**
     * Returns the block directly below the player's floored position. The on-ground flag does
     * not change this simplified target calculation.
     */
    public static int[] targetBelow(double playerX, double playerY, double playerZ,
                                    boolean onGround) {
        return new int[] {(int) Math.floor(playerX), (int) Math.floor(playerY) - 1,
                (int) Math.floor(playerZ)};
    }

    /** Returns whether the player should sneak near an unsupported edge. */
    public static boolean shouldSneak(double playerX, double playerY, double playerZ,
                                      double velocityY, boolean onGround,
                                      boolean hasBlockBelow) {
        return onGround && velocityY >= -0.1D && !hasBlockBelow;
    }

    /**
     * Returns the Minecraft yaw toward the target block center: 0 degrees faces +Z, 90 faces
     * -X, and -90 faces +X.
     */
    public static double yawToPlacement(double playerX, double playerZ,
                                        int targetX, int targetZ) {
        double dx = targetX + 0.5D - playerX;
        double dz = targetZ + 0.5D - playerZ;
        double yaw = Math.atan2(-dx, dz) * 180.0D / Math.PI;
        return yaw <= -180.0D ? 180.0D : yaw;
    }
}
