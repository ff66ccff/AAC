package dev.aac.game;

import java.lang.reflect.Method;

/**
 * Minimal reflective LWJGL GL11 wrapper for the 3D world pass (no compile-time LWJGL dependency).
 * Saves and restores the GL state it changes (texture, blend, depth test, line width, point size).
 */
final class WorldGl {
    private static final int TEXTURE_2D = 0x0DE1;
    private static final int BLEND = 0x0BE2;
    private static final int DEPTH_TEST = 0x0B71;
    private static final int SRC_ALPHA = 0x0302;
    private static final int ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int GL_POINTS = 0;
    private static final int GL_LINES = 1;
    private static final int GL_QUADS = 7;

    private final Method isEnabled, enable, disable, color, push, pop, begin, end;
    private final Method vertex, lineWidth, blendFunc, pointSize;

    private boolean textured, blended, depth;
    private float savedLineWidth = 1f;
    private float savedPointSize = 1f;
    private boolean dirty;

    WorldGl(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> gl = Class.forName("org.lwjgl.opengl.GL11", false, loader);
        isEnabled = gl.getMethod("glIsEnabled", int.class);
        enable = gl.getMethod("glEnable", int.class);
        disable = gl.getMethod("glDisable", int.class);
        color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
        push = gl.getMethod("glPushMatrix");
        pop = gl.getMethod("glPopMatrix");
        begin = gl.getMethod("glBegin", int.class);
        end = gl.getMethod("glEnd");
        vertex = gl.getMethod("glVertex3d", double.class, double.class, double.class);
        lineWidth = gl.getMethod("glLineWidth", float.class);
        pointSize = gl.getMethod("glPointSize", float.class);
        blendFunc = gl.getMethod("glBlendFunc", int.class, int.class);
    }

    boolean begin() {
        if (dirty) return false;
        try {
            textured = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(TEXTURE_2D)));
            blended = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(BLEND)));
            depth = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(DEPTH_TEST)));
            push.invoke(null);
            dirty = true;
            if (textured) disable.invoke(null, Integer.valueOf(TEXTURE_2D));
            if (!blended) enable.invoke(null, Integer.valueOf(BLEND));
            blendFunc.invoke(null, Integer.valueOf(SRC_ALPHA), Integer.valueOf(ONE_MINUS_SRC_ALPHA));
            if (depth) disable.invoke(null, Integer.valueOf(DEPTH_TEST));
            return true;
        } catch (Throwable failure) {
            dirty = false;
            return false;
        }
    }

    void end() {
        if (!dirty) return;
        dirty = false;
        try {
            lineWidth.invoke(null, Float.valueOf(1f));
            pointSize.invoke(null, Float.valueOf(1f));
            if (textured) enable.invoke(null, Integer.valueOf(TEXTURE_2D));
            if (!blended) disable.invoke(null, Integer.valueOf(BLEND));
            if (depth) enable.invoke(null, Integer.valueOf(DEPTH_TEST));
            pop.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    private void setColor(int argb) {
        try {
            color.invoke(null, Float.valueOf((argb >> 16 & 255) / 255f), Float.valueOf((argb >> 8 & 255) / 255f),
                    Float.valueOf((argb & 255) / 255f), Float.valueOf((argb >>> 24) / 255f));
        } catch (Throwable ignored) {
        }
    }

    /** Draws an axis-aligned box relative to the camera; coordinates are already camera-relative. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1,
             int argb, boolean outline, boolean fill, float lineWidth) {
        if (!dirty) return;
        try {
            if (fill) {
                setColor((argb & 0x00FFFFFF) | 0x33000000);
                begin.invoke(null, Integer.valueOf(GL_QUADS));
                quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
                quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
                quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
                quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
                quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
                end.invoke(null);
            }
            if (outline) {
                setColor(argb);
                this.lineWidth.invoke(null, Float.valueOf(lineWidth));
                begin.invoke(null, Integer.valueOf(GL_LINES));
                edge(x0, y0, z0, x1, y0, z0);
                edge(x1, y0, z0, x1, y0, z1);
                edge(x1, y0, z1, x0, y0, z1);
                edge(x0, y0, z1, x0, y0, z0);
                edge(x0, y1, z0, x1, y1, z0);
                edge(x1, y1, z0, x1, y1, z1);
                edge(x1, y1, z1, x0, y1, z1);
                edge(x0, y1, z1, x0, y1, z0);
                edge(x0, y0, z0, x0, y1, z0);
                edge(x1, y0, z0, x1, y1, z0);
                edge(x1, y0, z1, x1, y1, z1);
                edge(x0, y0, z1, x0, y1, z1);
                end.invoke(null);
            }
        } catch (Throwable ignored) {
        }
    }

    private void quad(double ax, double ay, double az, double bx, double by, double bz,
                      double cx, double cy, double cz, double dx, double dy, double dz) throws Exception {
        vertex.invoke(null, Double.valueOf(ax), Double.valueOf(ay), Double.valueOf(az));
        vertex.invoke(null, Double.valueOf(bx), Double.valueOf(by), Double.valueOf(bz));
        vertex.invoke(null, Double.valueOf(cx), Double.valueOf(cy), Double.valueOf(cz));
        vertex.invoke(null, Double.valueOf(dx), Double.valueOf(dy), Double.valueOf(dz));
    }

    private void edge(double ax, double ay, double az, double bx, double by, double bz) throws Exception {
        vertex.invoke(null, Double.valueOf(ax), Double.valueOf(ay), Double.valueOf(az));
        vertex.invoke(null, Double.valueOf(bx), Double.valueOf(by), Double.valueOf(bz));
    }

    /** Draws a polyline from interleaved xyz points (already camera-relative). */
    void polyline(double[] points, int argb, float lineWidth) {
        if (!dirty || points == null || points.length < 6) return;
        try {
            setColor(argb);
            this.lineWidth.invoke(null, Float.valueOf(lineWidth));
            begin.invoke(null, Integer.valueOf(GL_LINES));
            for (int i = 0; i + 5 < points.length; i += 3) {
                edge(points[i], points[i + 1], points[i + 2], points[i + 3], points[i + 4], points[i + 5]);
            }
            end.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    /** Draws a point cloud from interleaved xyz points (already camera-relative). */
    void points(double[] points, int argb, float size) {
        if (!dirty || points == null || points.length < 3) return;
        try {
            setColor(argb);
            pointSize.invoke(null, Float.valueOf(size));
            begin.invoke(null, Integer.valueOf(GL_POINTS));
            for (int i = 0; i + 2 < points.length; i += 3) {
                vertex.invoke(null, Double.valueOf(points[i]), Double.valueOf(points[i + 1]),
                        Double.valueOf(points[i + 2]));
            }
            end.invoke(null);
            pointSize.invoke(null, Float.valueOf(1f));
        } catch (Throwable ignored) {
        }
    }
}
