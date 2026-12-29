package dev.aac.core.modules.world;

import java.util.ArrayList;
import java.util.List;

/** Utility methods for scanning positions in a spherical block area. */
public final class BlockScanModel {
    /** Tests whether a position should be included in a scan. */
    public interface Scanner {
        boolean matches(int x, int y, int z);
    }

    /** Immutable integer position. */
    public static final class Pos {
        public final int x;
        public final int y;
        public final int z;

        /** Creates a position with the given coordinates. */
        public Pos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private BlockScanModel() {
    }

    /**
     * Scans matching positions in x, then y, then z order. The radius is clamped to 0..64,
     * and positions outside the spherical radius are skipped. The returned list is mutable.
     */
    public static List<Pos> scan(int centerX, int centerY, int centerZ, int radius,
                                 Scanner scanner, int limit) {
        List<Pos> positions = new ArrayList<Pos>();
        if (scanner == null || limit <= 0) {
            return positions;
        }

        int boundedRadius = radius < 0 ? 0 : (radius > 64 ? 64 : radius);
        int radiusSquared = boundedRadius * boundedRadius;
        for (int dx = -boundedRadius; dx <= boundedRadius; dx++) {
            for (int dy = -boundedRadius; dy <= boundedRadius; dy++) {
                for (int dz = -boundedRadius; dz <= boundedRadius; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radiusSquared) {
                        continue;
                    }
                    int x = centerX + dx;
                    int y = centerY + dy;
                    int z = centerZ + dz;
                    if (scanner.matches(x, y, z)) {
                        positions.add(new Pos(x, y, z));
                        if (positions.size() >= limit) {
                            return positions;
                        }
                    }
                }
            }
        }
        return positions;
    }

    /** Counts matching positions in the spherical area. */
    public static int count(int centerX, int centerY, int centerZ, int radius, Scanner scanner) {
        return scan(centerX, centerY, centerZ, radius, scanner, Integer.MAX_VALUE).size();
    }

    /** Returns the Euclidean distance between two integer positions. */
    public static double distance(int x1, int y1, int z1, int x2, int y2, int z2) {
        double dx = (double) x1 - (double) x2;
        double dy = (double) y1 - (double) y2;
        double dz = (double) z1 - (double) z2;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
