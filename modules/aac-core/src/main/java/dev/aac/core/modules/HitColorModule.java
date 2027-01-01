package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures the color used for normal and recently hit targets. */
public final class HitColorModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_CUSTOM = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_CUSTOM, "NORMAL", "CUSTOM"));
    private final Setting color = add(Setting.color("color", 0xFFFF3333));
    private final Setting hurtColor = add(Setting.color("hurt_color", 0xFFFFAA00));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.05, 1.0, 0.05));
    private final Setting blend = add(Setting.bool("blend", false));
    private final Setting blendTicks = add(Setting.number("blend_ticks", 8.0, 1.0, 20.0, 1.0)
            .visibleWhen(() -> blend.asBool()));
    private final Setting fill = add(Setting.bool("fill", true));
    private final Setting playersOnly = add(Setting.bool("players_only", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "hit_color";
    }

    /** Returns the overlay color, or -1 when this module does not override it. */
    public int colorFor(boolean recentlyHit) {
        if (!isEnabled() || !fill() || mode.asMode() == MODE_NORMAL) {
            return -1;
        }
        return applyOpacity(recentlyHit ? hurtColor.asColor() : color.asColor());
    }

    /** Returns the overlay color blended by remaining hurt ticks when blending is enabled. */
    public int colorFor(boolean recentlyHit, int hurtTicks) {
        if (!isEnabled() || !fill() || mode.asMode() == MODE_NORMAL) {
            return -1;
        }
        int normal = color.asColor();
        if (!recentlyHit) {
            return applyOpacity(normal);
        }
        int hurt = hurtColor.asColor();
        if (!blend.asBool() || hurtTicks <= 0) {
            return applyOpacity(hurt);
        }
        float factor = Math.max(0.0f, Math.min(1.0f,
                (float) hurtTicks / (float) blendTicks.asNumber()));
        return applyOpacity(ColorUtil.lerp(normal, hurt, factor));
    }

    /** Returns whether hit coloring is limited to players. */
    public boolean playersOnly() {
        return playersOnly.asBool();
    }

    /** Returns whether a filled overlay is drawn. */
    public boolean fill() {
        return fill.asBool();
    }

    /** Returns the configured overlay opacity. */
    public float opacity() {
        return (float) opacity.asNumber();
    }

    /** Returns whether hurt color blends over time. */
    public boolean blend() {
        return blend.asBool();
    }

    /** Returns whether an entity is included by the configured filters. */
    public boolean shouldApply(boolean isPlayer) {
        return isEnabled() && mode.asMode() != MODE_NORMAL
                && (!playersOnly.asBool() || isPlayer);
    }

    private int applyOpacity(int argb) {
        float value = (float) opacity.asNumber();
        return value >= 1.0f ? argb : ColorUtil.multiplyAlpha(argb, value);
    }
}
