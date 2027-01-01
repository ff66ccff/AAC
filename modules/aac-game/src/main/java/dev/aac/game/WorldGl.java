package dev.aac.game;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Minimal reflective LWJGL GL11 wrapper for the 3D world pass (no compile-time LWJGL dependency).
 * Saves and restores the GL state it changes (texture, blend, depth test, color, line width, point size).
 */
final class WorldGl implements WorldMarkers.Sink {
    private static final int TEXTURE_2D = 0x0DE1;
    private static final int BLEND = 0x0BE2;
    private static final int DEPTH_TEST = 0x0B71;
    private static final int SRC_ALPHA = 0x0302;
    private static final int ONE_MINUS_SRC_ALPHA = 0x0303;
    private static final int LIGHTING = 0x0B50, FOG = 0x0B60, ALPHA_TEST = 0x0BC0;
    private static final int GL_POINTS = 0;
    private static final int GL_LINES = 1;
    private static final int GL_QUADS = 7;

    private final Method enable, disable, color, begin, end, depthMask, depthFunc;
    private final Method vertex, lineWidth, blendFunc, pointSize, getFloat;
    private final GlAttributes attributes;
    private double offsetX, offsetY, offsetZ;
    private boolean primitive;
    private final FloatBuffer query = ByteBuffer.allocateDirect(64)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private boolean dirty;

    WorldGl(ClassLoader loader) throws ReflectiveOperationException {
        this(Class.forName("org.lwjgl.opengl.GL11", false, loader));
    }

    WorldGl(Class<?> gl) throws NoSuchMethodException {
        attributes = new GlAttributes(gl);
        depthMask = gl.getMethod("glDepthMask", boolean.class);
        depthFunc = gl.getMethod("glDepthFunc", int.class);
        enable = gl.getMethod("glEnable", int.class);
        disable = gl.getMethod("glDisable", int.class);
        color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
        begin = gl.getMethod("glBegin", int.class);
        end = gl.getMethod("glEnd");
        vertex = gl.getMethod("glVertex3d", double.class, double.class, double.class);
        lineWidth = gl.getMethod("glLineWidth", float.class);
        pointSize = gl.getMethod("glPointSize", float.class);
        blendFunc = gl.getMethod("glBlendFunc", int.class, int.class);
        getFloat = gl.getMethod("glGetFloat", int.class, FloatBuffer.class);
    }

    void matrix(int name, float[] values) throws ReflectiveOperationException {
        query.clear();
        getFloat.invoke(null, name, query);
        for (int i = 0; i < 16; i++) values[i] = query.get(i);
    }

    boolean begin() {
        if (dirty) return false;
        if (WorldFrame.collect(this)) return true;
        try {
            attributes.push(GlAttributes.DRAW);
            dirty = true;
            disable.invoke(null, TEXTURE_2D);
            disable.invoke(null, LIGHTING);
            disable.invoke(null, FOG);
            disable.invoke(null, ALPHA_TEST);
            enable.invoke(null, BLEND);
            blendFunc.invoke(null, SRC_ALPHA, ONE_MINUS_SRC_ALPHA);
            depthMask.invoke(null, false);
            depthFunc.invoke(null, 0x0203); // LEQUAL, including coplanar block faces.
            disable.invoke(null, DEPTH_TEST);
            return true;
        } catch (Throwable failure) {
            end();
            return false;
        }
    }

    void offset(double x, double y, double z) {
        offsetX = x;
        offsetY = y;
        offsetZ = z;
    }

    void end() {
        if (!dirty) return;
        dirty = false;
        finishPrimitive();
        offset(0, 0, 0);
        attributes.pop();
    }

    private void start(int mode) throws ReflectiveOperationException {
        begin.invoke(null, mode);
        primitive = true;
    }

    private void finishPrimitive() {
        if (!primitive) return;
        primitive = false;
        try {
            end.invoke(null);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private void point(double x, double y, double z) throws Exception {
        vertex.invoke(null, x + offsetX, y + offsetY, z + offsetZ);
    }

    /** Toggles depth testing for the following draws; restored by {@link #end()}. */
    @Override
    public void depthTest(boolean enabled) {
        if (!dirty && WorldFrame.defer(() -> depthTest(enabled))) return;
        if (!dirty) return;
        try {
            if (enabled) enable.invoke(null, Integer.valueOf(DEPTH_TEST));
            else disable.invoke(null, Integer.valueOf(DEPTH_TEST));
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
    @Override
    public void box(double x0, double y0, double z0, double x1, double y1, double z1,
             int argb, boolean outline, boolean fill, float lineWidth) {
        box(x0, y0, z0, x1, y1, z1, argb, (argb & 0x00FFFFFF) | (((argb >>> 24) / 5) << 24),
                outline, fill, lineWidth);
    }

    /** Draws a box with an explicit fill color so callers can apply their own opacity. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1,
             int outlineArgb, int fillArgb, boolean outline, boolean fill, float lineWidth) {
        if (!dirty) {
            WorldFrame.defer(() -> box(x0, y0, z0, x1, y1, z1, outlineArgb, fillArgb, outline, fill, lineWidth));
            return;
        }
        try {
            if (fill) {
                setColor(fillArgb);
                start(GL_QUADS);
                quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
                quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
                quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
                quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
                quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
                quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
                finishPrimitive();
            }
            if (outline) {
                setColor(outlineArgb);
                this.lineWidth.invoke(null, Float.valueOf(lineWidth));
                start(GL_LINES);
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
                finishPrimitive();
            }
        } catch (Throwable ignored) {
        } finally {
            finishPrimitive();
        }
    }

    /** Draws a single 3D line in camera-relative coordinates. */
    @Override
    public void line(double x0, double y0, double z0, double x1, double y1, double z1,
              int argb, float lineWidth) {
        if (!dirty) {
            WorldFrame.defer(() -> line(x0, y0, z0, x1, y1, z1, argb, lineWidth));
            return;
        }
        try {
            setColor(argb);
            this.lineWidth.invoke(null, Float.valueOf(lineWidth));
            start(GL_LINES);
            edge(x0, y0, z0, x1, y1, z1);
        } catch (Throwable ignored) {
        } finally {
            finishPrimitive();
        }
    }

    private void quad(double ax, double ay, double az, double bx, double by, double bz,
                      double cx, double cy, double cz, double dx, double dy, double dz) throws Exception {
        point(ax, ay, az);
        point(bx, by, bz);
        point(cx, cy, cz);
        point(dx, dy, dz);
    }

    private void edge(double ax, double ay, double az, double bx, double by, double bz) throws Exception {
        point(ax, ay, az);
        point(bx, by, bz);
    }

    /** Draws a polyline from interleaved xyz points (already camera-relative). */
    void polyline(double[] points, int argb, float lineWidth) {
        if (!dirty && WorldFrame.defer(() -> polyline(points, argb, lineWidth))) return;
        if (!dirty || points == null || points.length < 6) return;
        try {
            setColor(argb);
            this.lineWidth.invoke(null, Float.valueOf(lineWidth));
            start(GL_LINES);
            for (int i = 0; i + 5 < points.length; i += 3) {
                edge(points[i], points[i + 1], points[i + 2], points[i + 3], points[i + 4], points[i + 5]);
            }
        } catch (Throwable ignored) {
        } finally {
            finishPrimitive();
        }
    }

    /** Draws a point cloud from interleaved xyz points (already camera-relative). */
    void points(double[] points, int argb, float size) {
        if (!dirty && WorldFrame.defer(() -> points(points, argb, size))) return;
        if (!dirty || points == null || points.length < 3) return;
        try {
            setColor(argb);
            pointSize.invoke(null, Float.valueOf(size));
            start(GL_POINTS);
            for (int i = 0; i + 2 < points.length; i += 3) {
                point(points[i], points[i + 1], points[i + 2]);
            }
        } catch (Throwable ignored) {
        } finally {
            finishPrimitive();
        }
    }
}
