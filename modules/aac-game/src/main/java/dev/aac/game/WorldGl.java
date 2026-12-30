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
    private static final int CURRENT_COLOR = 0x0B00;
    private static final int LINE_WIDTH = 0x0B21;
    private static final int POINT_SIZE = 0x0B12;
    private static final int GL_POINTS = 0;
    private static final int GL_LINES = 1;
    private static final int GL_QUADS = 7;

    private final Method isEnabled, enable, disable, color, push, pop, begin, end;
    private final Method vertex, lineWidth, blendFunc, pointSize;
    private final Method getFloat;

    private boolean textured, blended, depth;
    private boolean colorSaved, lineWidthSaved, pointSizeSaved;
    private float savedLineWidth = 1f;
    private float savedPointSize = 1f;
    private final FloatBuffer savedColor = ByteBuffer.allocateDirect(64)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final FloatBuffer query = ByteBuffer.allocateDirect(64)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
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
        Method gf = null;
        try {
            gf = gl.getMethod("glGetFloat", int.class, FloatBuffer.class);
        } catch (Throwable ignored) {
        }
        getFloat = gf;
    }

    private boolean queryFloat(int name, float defaultValue) {
        if (getFloat == null) return defaultValue > 0f;
        try {
            query.clear();
            getFloat.invoke(null, Integer.valueOf(name), query);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    boolean begin() {
        if (dirty) return false;
        try {
            textured = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(TEXTURE_2D)));
            blended = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(BLEND)));
            depth = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(DEPTH_TEST)));
            colorSaved = queryFloat(CURRENT_COLOR, 1f);
            if (colorSaved) {
                savedColor.put(0, query.get(0));
                savedColor.put(1, query.get(1));
                savedColor.put(2, query.get(2));
                savedColor.put(3, query.get(3));
            }
            lineWidthSaved = queryFloat(LINE_WIDTH, 1f);
            if (lineWidthSaved) savedLineWidth = query.get(0);
            pointSizeSaved = queryFloat(POINT_SIZE, 1f);
            if (pointSizeSaved) savedPointSize = query.get(0);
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
            lineWidth.invoke(null, Float.valueOf(lineWidthSaved ? savedLineWidth : 1f));
            pointSize.invoke(null, Float.valueOf(pointSizeSaved ? savedPointSize : 1f));
            if (colorSaved) {
                color.invoke(null, Float.valueOf(savedColor.get(0)), Float.valueOf(savedColor.get(1)),
                        Float.valueOf(savedColor.get(2)), Float.valueOf(savedColor.get(3)));
            }
            if (textured) enable.invoke(null, Integer.valueOf(TEXTURE_2D));
            if (!blended) disable.invoke(null, Integer.valueOf(BLEND));
            if (depth) enable.invoke(null, Integer.valueOf(DEPTH_TEST));
            else disable.invoke(null, Integer.valueOf(DEPTH_TEST));
            pop.invoke(null);
        } catch (Throwable ignored) {
        }
    }

    /** Toggles depth testing for the following draws; restored by {@link #end()}. */
    @Override
    public void depthTest(boolean enabled) {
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
        if (!dirty) return;
        try {
            if (fill) {
                setColor(fillArgb);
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
                setColor(outlineArgb);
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

    /** Draws a single 3D line in camera-relative coordinates. */
    @Override
    public void line(double x0, double y0, double z0, double x1, double y1, double z1,
              int argb, float lineWidth) {
        if (!dirty) return;
        try {
            setColor(argb);
            this.lineWidth.invoke(null, Float.valueOf(lineWidth));
            begin.invoke(null, Integer.valueOf(GL_LINES));
            edge(x0, y0, z0, x1, y1, z1);
            end.invoke(null);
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
