package dev.aac.core.modules.render;

/** Pure helpers for block interaction reach and placement positions. */
public final class BlockReachModel {
    public static final double SURVIVAL_REACH = 4.5D;
    public static final double CREATIVE_REACH = 5.0D;

    private BlockReachModel() {
    }

    /** Returns whether the eye position is within reach of any point on the block. */
    public static boolean canInteract(double eyeX, double eyeY, double eyeZ,
                                      int blockX, int blockY, int blockZ, double maxReach) {
        if (maxReach <= 0.0D) {
            return false;
        }
        double closestX = clamp(eyeX, blockX, blockX + 1.0D);
        double closestY = clamp(eyeY, blockY, blockY + 1.0D);
        double closestZ = clamp(eyeZ, blockZ, blockZ + 1.0D);
        return LookVectorModel.distance(eyeX, eyeY, eyeZ, closestX, closestY, closestZ) <= maxReach;
    }

    /** Returns the player's eye position for the given player height and sneak state. */
    public static double[] eyePosition(double playerY, boolean sneaking) {
        return new double[] {playerY + (sneaking ? 1.54D : 1.62D)};
    }

    /** Returns the adjacent placement position, or null when the face is invalid. */
    public static int[] faceToPlace(int targetX, int targetY, int targetZ, int hitFace) {
        return BlockFaceModel.placeAgainst(targetX, targetY, targetZ, hitFace);
    }

    /** Returns the Euclidean distance from the eye position to the block center. */
    public static double distanceToBlock(double eyeX, double eyeY, double eyeZ,
                                         int bx, int by, int bz) {
        return LookVectorModel.distance(eyeX, eyeY, eyeZ,
                bx + 0.5D, by + 0.5D, bz + 0.5D);
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }
}
