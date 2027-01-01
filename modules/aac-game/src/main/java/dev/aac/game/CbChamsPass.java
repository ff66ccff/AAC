package dev.aac.game;

import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.render.ChamsModel;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Single-pass entity color/texture/polygon override for CheatBreaker. Uses LWJGL GL11 directly
 * through the game class loader, so it needs no obfuscated client class names.
 */
final class CbChamsPass {
    private static final int CURRENT_COLOR = 0x0B00, TEXTURE_2D = 0x0DE1, POLYGON_MODE = 0x0B40,
            LINE_WIDTH = 0x0B21;
    private static final int FRONT = 0x0404, BACK = 0x0405, BOTH = 0x0408, LINE = 0x1B01, FILL = 0x1B02;

    private final Method getFloat, getInteger, isEnabled, enable, disable, color, polygon, lineWidth;
    private final Frame[] frames = new Frame[16];
    private int depth, overflow;

    private static final class Frame {
        Object entity;
        boolean saved, textured, lineWidthSaved;
        float savedLineWidth = 1.0f;
        final FloatBuffer rgba = ByteBuffer.allocateDirect(64)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        final FloatBuffer widthBuf = ByteBuffer.allocateDirect(64)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        final IntBuffer modes = ByteBuffer.allocateDirect(64)
                .order(ByteOrder.nativeOrder()).asIntBuffer();
    }

    CbChamsPass(Class<?> gl) throws NoSuchMethodException {
        getFloat = gl.getMethod("glGetFloat", int.class, FloatBuffer.class);
        getInteger = gl.getMethod("glGetInteger", int.class, IntBuffer.class);
        isEnabled = gl.getMethod("glIsEnabled", int.class);
        enable = gl.getMethod("glEnable", int.class);
        disable = gl.getMethod("glDisable", int.class);
        color = gl.getMethod("glColor4f", float.class, float.class, float.class, float.class);
        polygon = gl.getMethod("glPolygonMode", int.class, int.class);
        lineWidth = gl.getMethod("glLineWidth", float.class);
    }

    void enter(Object entity, ChamsModule module, int hitColor) throws ReflectiveOperationException {
        if (module != null && !module.fill() && !module.outline()) module = null;
        if (depth == 0 && module == null && hitColor == -1) return;
        if (depth == frames.length) {
            overflow++;
            return;
        }
        Frame frame = frames[depth];
        if (frame == null) frames[depth] = frame = new Frame();
        depth++;
        frame.entity = entity;
        frame.saved = false;
        frame.lineWidthSaved = false;
        if (module == null && hitColor == -1) return;
        frame.rgba.clear();
        frame.modes.clear();
        getFloat.invoke(null, Integer.valueOf(CURRENT_COLOR), frame.rgba);
        getInteger.invoke(null, Integer.valueOf(POLYGON_MODE), frame.modes);
        frame.textured = Boolean.TRUE.equals(isEnabled.invoke(null, Integer.valueOf(TEXTURE_2D)));
        frame.saved = true;
        boolean textured = true;
        int argb;
        if (module != null) {
            ChamsModel.RenderType type = module.renderType();
            argb = module.renderVisiblePass() ? module.visibleColor() : module.hiddenColor();
            textured = ChamsModel.useTexture(type);
            boolean outlineMode = type == ChamsModel.RenderType.WIREFRAME || module.outline()
                    || !module.fill();
            if (outlineMode) {
                frame.widthBuf.clear();
                getFloat.invoke(null, Integer.valueOf(LINE_WIDTH), frame.widthBuf);
                frame.savedLineWidth = frame.widthBuf.get(0);
                frame.lineWidthSaved = true;
                float width = module.outlineWidth();
                if (width > 0.0f) lineWidth.invoke(null, Float.valueOf(width));
            }
            polygon.invoke(null, Integer.valueOf(BOTH),
                    Integer.valueOf(outlineMode ? LINE : FILL));
        } else {
            argb = hitColor;
            polygon.invoke(null, Integer.valueOf(BOTH), Integer.valueOf(FILL));
        }
        (textured ? enable : disable).invoke(null, Integer.valueOf(TEXTURE_2D));
        color.invoke(null, Float.valueOf((argb >> 16 & 255) / 255f),
                Float.valueOf((argb >> 8 & 255) / 255f),
                Float.valueOf((argb & 255) / 255f), Float.valueOf((argb >>> 24) / 255f));
    }

    void exit(Object entity) throws ReflectiveOperationException {
        if (overflow > 0) {
            overflow--;
            return;
        }
        int index = depth - 1;
        while (index >= 0 && frames[index].entity != entity) index--;
        if (index < 0) return;
        while (depth > index) pop();
    }

    private void pop() throws ReflectiveOperationException {
        Frame frame = frames[--depth];
        frame.entity = null;
        if (!frame.saved) return;
        ReflectiveOperationException failure = null;
        try {
            polygon.invoke(null, FRONT, frame.modes.get(0));
        } catch (ReflectiveOperationException e) {
            failure = e;
        }
        try {
            polygon.invoke(null, BACK, frame.modes.get(1));
        } catch (ReflectiveOperationException e) {
            failure = e;
        }
        try {
            (frame.textured ? enable : disable).invoke(null, TEXTURE_2D);
        } catch (ReflectiveOperationException e) {
            failure = e;
        }
        try {
            FloatBuffer c = frame.rgba;
            color.invoke(null, c.get(0), c.get(1), c.get(2), c.get(3));
        } finally {
            if (frame.lineWidthSaved) lineWidth.invoke(null, frame.savedLineWidth);
        }
        if (failure != null) throw failure;
    }

    void unwind() {
        overflow = 0;
        while (depth > 0) {
            try {
                pop();
            } catch (Throwable ignored) {
                // pop already released this slot. Keep unwinding the outer frames.
            }
        }
    }
}
