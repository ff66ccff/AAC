package dev.aac.core.modules.render;

/** Pure voxel ray tracing helpers. */
public final class RayTraceModel {
    private static final int MAX_STEPS = 1024;

    private RayTraceModel() {
    }

    /** A solid block hit by a ray. */
    public static final class Hit {
        public final int x;
        public final int y;
        public final int z;
        public final int face;
        public final double distance;

        public Hit(int x, int y, int z, int face, double distance) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.face = face;
            this.distance = distance;
        }
    }

    /** Checks whether a block coordinate is solid. */
    public interface BlockTester {
        boolean isSolid(int x, int y, int z);
    }

    /** Traces a normalized ray through blocks and returns its first solid hit. */
    public static Hit trace(double startX, double startY, double startZ,
                            double dirX, double dirY, double dirZ,
                            double maxDistance, BlockTester tester) {
        if (tester == null || maxDistance <= 0.0D || Double.isNaN(maxDistance)) {
            return null;
        }
        double length = Math.hypot(Math.hypot(dirX, dirY), dirZ);
        if (length == 0.0D || Double.isNaN(length) || Double.isInfinite(length)) {
            return null;
        }
        dirX /= length;
        dirY /= length;
        dirZ /= length;

        int x = floor(startX);
        int y = floor(startY);
        int z = floor(startZ);
        if (tester.isSolid(x, y, z)) {
            return new Hit(x, y, z, -1, 0.0D);
        }

        int stepX = directionStep(dirX);
        int stepY = directionStep(dirY);
        int stepZ = directionStep(dirZ);
        double deltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dirX);
        double deltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dirY);
        double deltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dirZ);
        double maxX = initialBoundary(startX, x, dirX, stepX, deltaX);
        double maxY = initialBoundary(startY, y, dirY, stepY, deltaY);
        double maxZ = initialBoundary(startZ, z, dirZ, stepZ, deltaZ);

        for (int i = 0; i < MAX_STEPS; i++) {
            double distance;
            int face;
            if (maxX <= maxY && maxX <= maxZ) {
                distance = maxX;
                maxX += deltaX;
                x += stepX;
                face = stepX > 0 ? BlockFaceModel.WEST : BlockFaceModel.EAST;
            } else if (maxY <= maxZ) {
                distance = maxY;
                maxY += deltaY;
                y += stepY;
                face = stepY > 0 ? BlockFaceModel.DOWN : BlockFaceModel.UP;
            } else {
                distance = maxZ;
                maxZ += deltaZ;
                z += stepZ;
                face = stepZ > 0 ? BlockFaceModel.NORTH : BlockFaceModel.SOUTH;
            }
            if (distance > maxDistance || Double.isInfinite(distance)) {
                return null;
            }
            if (tester.isSolid(x, y, z)) {
                return new Hit(x, y, z, face, distance);
            }
        }
        return null;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static int directionStep(double direction) {
        return direction > 0.0D ? 1 : (direction < 0.0D ? -1 : 0);
    }

    private static double initialBoundary(double start, int block, double direction,
                                          int step, double delta) {
        if (step > 0) {
            return (block + 1.0D - start) / direction;
        }
        if (step < 0) {
            return (start - block) / -direction;
        }
        return delta;
    }
}
