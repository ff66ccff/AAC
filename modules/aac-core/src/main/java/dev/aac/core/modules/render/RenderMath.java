package dev.aac.core.modules.render;

/** Pure geometry helpers used by render features. */
public final class RenderMath {
    private static final float MIN_CLIP_W = 1.0e-6F;

    private RenderMath() {
    }

    /** An immutable three-dimensional vector. */
    public static final class Vec3 {
        public final double x;
        public final double y;
        public final double z;

        public Vec3(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        /** Returns a linear interpolation toward {@code to}. */
        public Vec3 lerp(Vec3 to, float t) {
            return interpolate(this, to, t);
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Vec3)) {
                return false;
            }
            Vec3 vector = (Vec3) other;
            return Double.compare(x, vector.x) == 0
                    && Double.compare(y, vector.y) == 0
                    && Double.compare(z, vector.z) == 0;
        }

        @Override
        public int hashCode() {
            long bits = Double.doubleToLongBits(x);
            int result = (int) (bits ^ (bits >>> 32));
            bits = Double.doubleToLongBits(y);
            result = 31 * result + (int) (bits ^ (bits >>> 32));
            bits = Double.doubleToLongBits(z);
            return 31 * result + (int) (bits ^ (bits >>> 32));
        }

        @Override
        public String toString() {
            return "Vec3{x=" + x + ", y=" + y + ", z=" + z + "}";
        }
    }

    /** A projected point; depth is clip-space w. */
    public static final class Projected {
        public final float screenX;
        public final float screenY;
        public final float depth;
        public final boolean visible;

        private Projected(float screenX, float screenY, float depth, boolean visible) {
            this.screenX = screenX;
            this.screenY = screenY;
            this.depth = depth;
            this.visible = visible;
        }
    }

    /** Interpolates between two points, clamping partial ticks to [0, 1]. */
    public static Vec3 interpolate(Vec3 prev, Vec3 cur, float partialTicks) {
        float t = Math.max(0.0F, Math.min(1.0F, partialTicks));
        return new Vec3(prev.x + (cur.x - prev.x) * t,
                prev.y + (cur.y - prev.y) * t,
                prev.z + (cur.z - prev.z) * t);
    }

    /** Projects a point through column-major OpenGL model-view and projection matrices. */
    public static Projected project(Vec3 point, float[] modelView, float[] projection,
            int viewportX, int viewportY, int viewportWidth, int viewportHeight) {
        if (point == null || !hasMatrix(modelView) || !hasMatrix(projection)) {
            return invisible();
        }
        double[] view = transform(modelView, point.x, point.y, point.z, 1.0D);
        double[] clip = transform(projection, view[0], view[1], view[2], view[3]);
        double w = clip[3];
        if (w <= MIN_CLIP_W) {
            return invisible();
        }
        double ndcX = clip[0] / w;
        double ndcY = clip[1] / w;
        float screenX = (float) (viewportX + (ndcX * 0.5D + 0.5D) * viewportWidth);
        float screenY = (float) (viewportY + (1.0D - (ndcY * 0.5D + 0.5D)) * viewportHeight);
        return new Projected(screenX, screenY, (float) w, true);
    }

    /** Projects a point through identity matrices into a viewport at the origin. */
    public static Projected projectIdentity(Vec3 point, int viewportWidth, int viewportHeight) {
        float[] identity = identityMatrix();
        return project(point, identity, identity, 0, 0, viewportWidth, viewportHeight);
    }

    /** Expands each side of an axis-aligned box by the given amount. */
    public static float[] expandBox(float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, float amount) {
        return new float[] {minX - amount, minY - amount, minZ - amount,
                maxX + amount, maxY + amount, maxZ + amount};
    }

    /** Returns the Euclidean distance between two points. */
    public static double distance(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Tests whether a homogeneous clip-space point lies inside all six clip planes. */
    public static boolean inFrustum(float[] clip) {
        if (clip == null || clip.length < 4) {
            return false;
        }
        float x = clip[0];
        float y = clip[1];
        float z = clip[2];
        float w = clip[3];
        return w > 0.0F && x >= -w && x <= w && y >= -w && y <= w
                && z >= -w && z <= w;
    }

    private static boolean hasMatrix(float[] matrix) {
        return matrix != null && matrix.length >= 16;
    }

    private static double[] transform(float[] matrix, double x, double y, double z, double w) {
        return new double[] {
                matrix[0] * x + matrix[4] * y + matrix[8] * z + matrix[12] * w,
                matrix[1] * x + matrix[5] * y + matrix[9] * z + matrix[13] * w,
                matrix[2] * x + matrix[6] * y + matrix[10] * z + matrix[14] * w,
                matrix[3] * x + matrix[7] * y + matrix[11] * z + matrix[15] * w
        };
    }

    private static Projected invisible() {
        return new Projected(0.0F, 0.0F, -1.0F, false);
    }

    private static float[] identityMatrix() {
        return new float[] {
                1.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 1.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        };
    }
}
