package dev.aac.core.modules.render;

/** Pure geometry helpers for ESP boxes and tracer lines. */
public final class EspModel {
    private static final double DEFAULT_WIDTH = 0.6D;
    private static final double DEFAULT_HEIGHT = 1.8D;

    private EspModel() {
    }

    /** An immutable axis-aligned entity box. */
    public static final class EntityBox {
        public final double minX;
        public final double minY;
        public final double minZ;
        public final double maxX;
        public final double maxY;
        public final double maxZ;

        public EntityBox(double minX, double minY, double minZ,
                double maxX, double maxY, double maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }
    }

    /** An immutable projected screen rectangle. */
    public static final class ScreenRect {
        public final float x;
        public final float y;
        public final float width;
        public final float height;
        public final boolean valid;

        public ScreenRect(float x, float y, float width, float height, boolean valid) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.valid = valid;
        }

        public float right() {
            return x + width;
        }

        public float bottom() {
            return y + height;
        }

        public float centerX() {
            return x + width / 2.0F;
        }

        public float centerY() {
            return y + height / 2.0F;
        }
    }

    /** A screen viewport with half-open bounds. */
    public static final class Viewport {
        public final int width;
        public final int height;

        public Viewport(int width, int height) {
            this.width = width;
            this.height = height;
        }

        /** Returns whether a point lies inside the half-open viewport. */
        public boolean contains(float x, float y) {
            return x >= 0.0F && x < width && y >= 0.0F && y < height;
        }
    }

    /** Creates a box around the entity's feet-centered X/Z position. */
    public static EntityBox entityBox(double x, double y, double z, double width, double height) {
        double actualWidth = width <= 0.0D ? DEFAULT_WIDTH : width;
        double actualHeight = height <= 0.0D ? DEFAULT_HEIGHT : height;
        double halfWidth = actualWidth / 2.0D;
        return new EntityBox(x - halfWidth, y, z - halfWidth,
                x + halfWidth, y + actualHeight, z + halfWidth);
    }

    /** Projects the visible corners of an entity box into a screen rectangle. */
    public static ScreenRect projectBox(double x, double y, double z, double width, double height,
            float[] modelView, float[] projection, int screenW, int screenH) {
        if (screenW <= 0 || screenH <= 0 || modelView == null || projection == null) {
            return invalidRect();
        }
        EntityBox box = entityBox(x, y, z, width, height);
        double minScreenX = Double.POSITIVE_INFINITY;
        double minScreenY = Double.POSITIVE_INFINITY;
        double maxScreenX = Double.NEGATIVE_INFINITY;
        double maxScreenY = Double.NEGATIVE_INFINITY;
        int visibleCount = 0;
        for (int ix = 0; ix < 2; ix++) {
            double px = ix == 0 ? box.minX : box.maxX;
            for (int iy = 0; iy < 2; iy++) {
                double py = iy == 0 ? box.minY : box.maxY;
                for (int iz = 0; iz < 2; iz++) {
                    double pz = iz == 0 ? box.minZ : box.maxZ;
                    RenderMath.Projected point = RenderMath.project(new RenderMath.Vec3(px, py, pz),
                            modelView, projection, 0, 0, screenW, screenH);
                    if (point.depth <= 0.0F) {
                        return invalidRect();
                    }
                    if (point.visible) {
                        minScreenX = Math.min(minScreenX, point.screenX);
                        minScreenY = Math.min(minScreenY, point.screenY);
                        maxScreenX = Math.max(maxScreenX, point.screenX);
                        maxScreenY = Math.max(maxScreenY, point.screenY);
                        visibleCount++;
                    }
                }
            }
        }
        double rectWidth = maxScreenX - minScreenX;
        double rectHeight = maxScreenY - minScreenY;
        if (visibleCount == 0 || rectWidth <= 0.0D || rectHeight <= 0.0D) {
            return invalidRect();
        }
        return new ScreenRect((float) minScreenX, (float) minScreenY,
                (float) rectWidth, (float) rectHeight, true);
    }

    /** Returns a line from the bottom-center of the screen to a target pixel. */
    public static float[] tracerLine(float screenW, float screenH, int targetX, int targetY) {
        return new float[] {screenW / 2.0F, screenH, targetX, targetY};
    }

    /** Interpolates each ARGB channel between near and far colors. */
    public static int colorForDistance(double distance, int nearColor, int farColor,
            double maxDistance) {
        if (maxDistance <= 0.0D || distance >= maxDistance) {
            return farColor;
        }
        if (distance <= 0.0D) {
            return nearColor;
        }
        double t = distance / maxDistance;
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int nearChannel = (nearColor >>> shift) & 0xFF;
            int farChannel = (farColor >>> shift) & 0xFF;
            int channel = (int) Math.round(nearChannel + (farChannel - nearChannel) * t);
            result |= channel << shift;
        }
        return result;
    }

    private static ScreenRect invalidRect() {
        return new ScreenRect(0.0F, 0.0F, 0.0F, 0.0F, false);
    }
}
