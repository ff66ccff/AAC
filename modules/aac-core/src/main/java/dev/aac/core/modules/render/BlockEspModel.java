package dev.aac.core.modules.render;

import java.util.List;
import java.util.Objects;

/** Pure helpers for selecting and projecting block ESP targets. */
public final class BlockEspModel {
    private BlockEspModel() {
    }

    /** Immutable data for one block target. */
    public static final class Block {
        public final int x;
        public final int y;
        public final int z;
        public final String name;
        public final double distance;

        public Block(int x, int y, int z, String name, double distance) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.name = name;
            this.distance = distance;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Block)) {
                return false;
            }
            Block block = (Block) other;
            return x == block.x && y == block.y && z == block.z
                    && Double.compare(distance, block.distance) == 0
                    && Objects.equals(name, block.name);
        }

        @Override
        public int hashCode() {
            int result = 31 * (31 * (31 * x + y) + z);
            result = 31 * result + (name == null ? 0 : name.hashCode());
            long bits = Double.doubleToLongBits(distance);
            return 31 * result + (int) (bits ^ (bits >>> 32));
        }
    }

    /** Returns the nearest candidate within the maximum center-to-center distance. */
    public static Block nearest(int playerBlockX, int playerBlockY, int playerBlockZ,
            List<Block> candidates, double maxDistance) {
        if (candidates == null || candidates.isEmpty() || Double.isNaN(maxDistance)
                || maxDistance < 0.0D) {
            return null;
        }
        double playerX = playerBlockX + 0.5D;
        double playerY = playerBlockY + 0.5D;
        double playerZ = playerBlockZ + 0.5D;
        Block nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Block candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            double dx = playerX - (candidate.x + 0.5D);
            double dy = playerY - (candidate.y + 0.5D);
            double dz = playerZ - (candidate.z + 0.5D);
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= maxDistance && distance < nearestDistance) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    /** Projects a one-by-one block box into screen coordinates. */
    public static EspModel.ScreenRect projectBlock(int x, int y, int z,
            float[] modelView, float[] projection, int screenW, int screenH) {
        return EspModel.projectBox(x + 0.5D, y, z + 0.5D, 1.0D, 1.0D,
                modelView, projection, screenW, screenH);
    }

    /** Returns the ESP color for a block at the supplied distance. */
    public static int colorForBlock(double distance, int nearColor, int farColor,
            double maxDistance) {
        return EspModel.colorForDistance(distance, nearColor, farColor, maxDistance);
    }

    /** Returns whether a valid screen rectangle intersects the screen. */
    public static boolean isVisible(EspModel.ScreenRect rectangle, int screenW, int screenH) {
        return rectangle != null && rectangle.valid && screenW > 0 && screenH > 0
                && rectangle.x < screenW && rectangle.right() > 0.0F
                && rectangle.y < screenH && rectangle.bottom() > 0.0F;
    }
}
