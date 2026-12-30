package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls the inventory background blur or dim effect. */
public final class InventoryBlurModule extends AacModule {
    private static final int MODE_BLUR = 0;
    private static final int MODE_DIM = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_BLUR, "BLUR", "DIM"));
    private final Setting radius = add(Setting.number("radius", 6.0, 1.0, 20.0, 0.5));
    private final Setting opacity = add(Setting.number("opacity", 0.6, 0.0, 1.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF000000));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting fadeSpeed = add(Setting.number("fade_speed", 0.25, 0.01, 1.0, 0.01)
            .visibleWhen(() -> fade.asBool()));
    private final Setting maxLevels = add(Setting.number("max_levels", 4.0, 1.0, 6.0, 1.0));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "inventory_blur";
    }

    /** Returns whether the effect should be applied to an open inventory. */
    public boolean active(boolean inventoryOpen) {
        return isEnabled() && inventoryOpen;
    }

    /** Returns the configured blur radius for blur mode, or zero in dim mode. */
    public float blurRadius() {
        return mode.asMode() == MODE_BLUR ? (float) radius.asNumber() : 0.0f;
    }

    /** Returns the configured dim alpha for dim mode, or zero in blur mode. */
    public float dimAlpha() {
        return mode.asMode() == MODE_DIM ? (float) opacity.asNumber() : 0.0f;
    }

    /** Returns the dim fallback alpha used when no GPU blur shader is available. */
    public float renderAlpha() {
        if (!isEnabled()) {
            return 0.0f;
        }
        // BLUR mode falls back to a lighter translucent dim because blur needs a shader/FBO.
        return mode.asMode() == MODE_DIM ? (float) opacity.asNumber()
                : (float) (opacity.asNumber() * 0.5);
    }

    /** Returns the blend alpha used by the real framebuffer blur path. */
    public float blurAlpha() {
        if (!isEnabled() || mode.asMode() != MODE_BLUR) {
            return 0.0f;
        }
        float alpha = (float) opacity.asNumber();
        return alpha < 0.0f ? 0.0f : (alpha > 1.0f ? 1.0f : alpha);
    }

    /** Returns the number of down/up blur passes for the configured radius. */
    public int blurLevels() {
        if (mode.asMode() != MODE_BLUR) {
            return 0;
        }
        int levels = 1 + (int) Math.round(radius.asNumber() / 4.0);
        int cap = maxLevels.asInt();
        return Math.max(1, Math.min(cap, levels));
    }

    /** Returns the background overlay ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether alpha fading is enabled when opening and closing inventories. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns the fade speed in [0.01, 1.0]. */
    public float fadeSpeed() {
        return (float) fadeSpeed.asNumber();
    }

    /** Returns the maximum number of blur passes. */
    public int maxLevels() {
        return maxLevels.asInt();
    }

    /** Advances a fade alpha toward the target alpha by the configured fade speed. */
    public float fadeAlpha(float currentAlpha, boolean activeNow, float delta) {
        float target = activeNow && isEnabled() ? renderAlpha() : 0.0f;
        if (!fade.asBool()) {
            return target;
        }
        float step = (float) fadeSpeed.asNumber() * Math.max(0.0f, delta);
        if (currentAlpha < target) {
            return Math.min(target, currentAlpha + step);
        }
        if (currentAlpha > target) {
            return Math.max(target, currentAlpha - step);
        }
        return target;
    }

    /** Returns the size of a downscaled blur buffer dimension for a level. */
    public static int scaledDimension(int size, int level) {
        int shift = Math.max(0, level);
        int scaled = size >> shift;
        return scaled < 1 ? 1 : scaled;
    }
}
