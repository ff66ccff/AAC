package dev.aac.core.modules.render;

/** Pure distance and camera-space visibility checks for rendered entities. */
public final class RenderCullingModel {
    private RenderCullingModel() {
    }

    /** Returns whether an offset is within a positive maximum Euclidean distance. */
    public static boolean inRange(double dx, double dy, double dz, double maxDistance) {
        if (maxDistance <= 0.0D) {
            return false;
        }
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        return distanceSquared <= maxDistance * maxDistance;
    }

    /** Transforms a world point relative to the camera into view space. */
    public static double[] viewSpace(float[] view, double x, double y, double z,
            double cx, double cy, double cz) {
        double dx = x - cx;
        double dy = y - cy;
        double dz = z - cz;
        return new double[] {
                view[0] * dx + view[4] * dy + view[8] * dz + view[12],
                view[1] * dx + view[5] * dy + view[9] * dz + view[13],
                view[2] * dx + view[6] * dy + view[10] * dz + view[14]
        };
    }

    /** Returns whether a point is at least the near distance in front of the camera. */
    public static boolean inFront(double vz, double near) {
        return vz <= -near;
    }

    /** Returns whether a world point is within range and in front of the camera. */
    public static boolean visible(float[] view, float[] proj, double x, double y, double z,
            double cx, double cy, double cz, double near, double maxDistance) {
        if (!inRange(x - cx, y - cy, z - cz, maxDistance)) {
            return false;
        }
        double[] point = viewSpace(view, x, y, z, cx, cy, cz);
        return inFront(point[2], near);
    }

    /** Clamps a requested count to the inclusive range from zero to max. */
    public static int cap(int requested, int max) {
        int upper = Math.max(0, max);
        return Math.max(0, Math.min(requested, upper));
    }

    /** Stable per-position sampling prevents per-frame chance flicker. */
    public static boolean sample(long key, double percent) {
        if (percent >= 100) return true;
        if (!(percent > 0)) return false;
        long bits = key + 0x9E3779B97F4A7C15L;
        bits = (bits ^ (bits >>> 30)) * 0xBF58476D1CE4E5B9L;
        bits = (bits ^ (bits >>> 27)) * 0x94D049BB133111EBL;
        return ((bits ^ (bits >>> 31)) >>> 11) * 0x1.0p-53 < percent / 100;
    }
}
