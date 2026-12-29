package dev.aac.core.modules.render;

/** Pure helpers for block face directions and placement positions. */
public final class BlockFaceModel {
    public static final int DOWN = 0;
    public static final int UP = 1;
    public static final int NORTH = 2;
    public static final int SOUTH = 3;
    public static final int WEST = 4;
    public static final int EAST = 5;

    private static final int[][] OFFSETS = new int[][] {
            {0, -1, 0},
            {0, 1, 0},
            {0, 0, -1},
            {0, 0, 1},
            {-1, 0, 0},
            {1, 0, 0}
    };

    private BlockFaceModel() {
    }

    /** Returns the block-coordinate offset for a face, or null for an unknown face. */
    public static int[] faceOffset(int face) {
        if (face < DOWN || face > EAST) {
            return null;
        }
        return OFFSETS[face].clone();
    }

    /** Returns the face opposite the given face, or -1 for an unknown face. */
    public static int opposite(int face) {
        switch (face) {
            case DOWN: return UP;
            case UP: return DOWN;
            case NORTH: return SOUTH;
            case SOUTH: return NORTH;
            case WEST: return EAST;
            case EAST: return WEST;
            default: return -1;
        }
    }

    /** Returns the face most closely aligned with a normal, or -1 for a zero vector. */
    public static int faceFromNormal(double x, double y, double z) {
        double absX = Math.abs(x);
        double absY = Math.abs(y);
        double absZ = Math.abs(z);
        if (absX == 0.0D && absY == 0.0D && absZ == 0.0D) {
            return -1;
        }
        if (absX >= absY && absX >= absZ) {
            return x < 0.0D ? WEST : EAST;
        }
        if (absY >= absZ) {
            return y < 0.0D ? DOWN : UP;
        }
        return z < 0.0D ? NORTH : SOUTH;
    }

    /** Returns the center point of a block face, or null for an unknown face. */
    public static double[] faceCenter(int blockX, int blockY, int blockZ, int face) {
        int[] offset = faceOffset(face);
        if (offset == null) {
            return null;
        }
        return new double[] {
                blockX + 0.5D + 0.5D * offset[0],
                blockY + 0.5D + 0.5D * offset[1],
                blockZ + 0.5D + 0.5D * offset[2]
        };
    }

    /** Returns the adjacent block position beyond the target face, or null for an unknown face. */
    public static int[] placeAgainst(int targetX, int targetY, int targetZ, int face) {
        int[] offset = faceOffset(face);
        if (offset == null) {
            return null;
        }
        return new int[] {targetX + offset[0], targetY + offset[1], targetZ + offset[2]};
    }
}
