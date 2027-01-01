package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Provides clear and tinted water render settings for a game adapter. */
public final class ClearWaterModule extends AacModule {
    private static final int MODE_CLEAR = 0;
    private static final int MODE_TINTED = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_CLEAR, "CLEAR", "TINTED"));
    private final Setting opacity = add(Setting.number("opacity", 0.25, 0.05, 1.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF3355FF));
    private final Setting affectFog = add(Setting.bool("affect_fog", true));
    private final Setting fogStart = add(Setting.number("fog_start", 0.0, 0.0, 0.9, 0.05));
    private final Setting fogEnd = add(Setting.number("fog_end", 64.0, 8.0, 256.0, 8.0));
    private final Setting depthFade = add(Setting.bool("depth_fade", false));
    private final Setting fadeDistance = add(Setting.number("fade_distance", 32.0, 4.0, 128.0, 4.0)
            .visibleWhen(() -> depthFade.asBool()));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "clear_water";
    }

    /** Returns the water fog density requested by this module. */
    public float waterFogDensity() {
        if (!isEnabled() || !affectFog.asBool()) {
            return 1.0f;
        }
        return mode.asMode() == MODE_CLEAR ? 0.0f : (float) opacity.asNumber();
    }

    /** Returns whether this module is active for rendering. */
    public boolean enabledForRender() {
        return isEnabled() && affectFog();
    }

    /** Returns whether fog modification is enabled. */
    public boolean affectFog() {
        return affectFog.asBool();
    }

    /** Returns the normalized underwater fog start distance. */
    public float fogStart() {
        return (float) fogStart.asNumber();
    }

    /** Returns the underwater fog end distance in blocks. */
    public float fogEnd() {
        return (float) fogEnd.asNumber();
    }

    /** Returns whether depth-based tint fading is enabled. */
    public boolean depthFade() {
        return depthFade.asBool();
    }

    /** Returns the depth fade distance in blocks. */
    public float fadeDistance() {
        return (float) fadeDistance.asNumber();
    }

    /** Returns the configured ARGB water tint. */
    public int tint() {
        return color.asColor();
    }

    /** Returns the tint color with optional depth-based alpha fading. */
    public int tintFor(double depth) {
        int base = color.asColor();
        if (!depthFade.asBool()) {
            return base;
        }
        double clamped = Math.max(0.0, Math.min(1.0, depth / fadeDistance.asNumber()));
        return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.8));
    }

    /** Returns the fog tint as normalized {r, g, b} used while rendering water fog. */
    public float[] fogColor() {
        if (mode.asMode() == MODE_CLEAR) {
            return new float[] {0.88f, 0.95f, 1.0f};
        }
        int argb = color.asColor();
        return new float[] {
                ((argb >> 16) & 255) / 255.0f,
                ((argb >> 8) & 255) / 255.0f,
                (argb & 255) / 255.0f
        };
    }
}
