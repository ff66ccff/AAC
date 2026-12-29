package dev.aac.core.modules.render;

import dev.aac.core.util.ColorUtil;

/** Pure rendering decisions for chams model passes. */
public final class ChamsModel {
    /** Available model rendering styles. */
    public enum RenderType {
        FLAT,
        TEXTURED,
        WIREFRAME
    }

    private ChamsModel() {
    }

    /** Returns the color selected for a visible or hidden model. */
    public static int visibilityColor(RenderType type, boolean visible, int visibleColor,
                                      int hiddenColor) {
        return visible ? visibleColor : hiddenColor;
    }

    /** Returns whether the rendering style uses the model texture. */
    public static boolean useTexture(RenderType type) {
        return type == RenderType.TEXTURED;
    }

    /** Returns whether the rendering style has a filled overlay pass. */
    public static boolean overlayPass(RenderType type) {
        return type == RenderType.FLAT || type == RenderType.TEXTURED;
    }

    /** Creates an evenly interpolated ARGB gradient including both endpoints. */
    public static int[] gradient(int fromArgb, int toArgb, int count) {
        if (count <= 0) {
            return new int[0];
        }
        int[] colors = new int[count];
        if (count == 1) {
            colors[0] = fromArgb;
            return colors;
        }
        for (int i = 0; i < count; i++) {
            colors[i] = ColorUtil.lerp(fromArgb, toArgb, (float) i / (count - 1));
        }
        return colors;
    }
}
