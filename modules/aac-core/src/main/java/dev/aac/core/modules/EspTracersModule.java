package dev.aac.core.modules;

import dev.aac.core.modules.render.EspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Holds tracer rendering options and filters candidate entities. */
public final class EspTracersModule extends AacModule {
    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;
    private static final int COLOR_DISTANCE = 2;
    private static final int COLOR_HEALTH = 3;

    private static final int ORIGIN_BOTTOM = 0;
    private static final int ORIGIN_CROSSHAIR = 1;
    private static final int ORIGIN_FEET = 2;

    private final Setting color = add(Setting.color("color", 0xFF00FF00));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting throughWalls = add(Setting.bool("through_walls", false));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting width = add(Setting.number("width", 1.5, 0.5, 4.0, 0.5));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC,
            "STATIC", "RAINBOW", "DISTANCE", "HEALTH"));
    private final Setting farColor = add(Setting.color("far_color", 0xFFFF0000)
            .visibleWhen(() -> colorMode.asMode() == COLOR_DISTANCE));
    private final Setting origin = add(Setting.mode("tracer_origin", ORIGIN_BOTTOM,
            "BOTTOM", "CROSSHAIR", "FEET"));
    private final Setting limit = add(Setting.number("limit", 128.0, 1.0, 512.0, 1.0));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting showInvisible = add(Setting.bool("show_invisible", false));
    private final Setting renderSelf = add(Setting.bool("render_self", false));

    public boolean throughWalls() { return throughWalls.asBool(); }

    public boolean renderSelf() { return renderSelf.asBool(); }

    public double distance() { return distance.asNumber(); }

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "tracers";
    }

    /** Returns whether a candidate entity passes the configured tracer filters. */
    public boolean shouldDraw(double entityDistance, boolean entityIsPlayer, boolean hasLineOfSight) {
        return shouldDraw(entityDistance, entityIsPlayer, hasLineOfSight, false, false);
    }

    /** Returns whether a candidate entity passes filters including invisibility and self flags. */
    public boolean shouldDraw(double entityDistance, boolean entityIsPlayer, boolean hasLineOfSight,
                              boolean entityInvisible, boolean self) {
        if (!isEnabled() || Double.isNaN(entityDistance) || entityDistance <= 0.0
                || entityDistance > distance.asNumber()) {
            return false;
        }
        if (playersOnly.asBool() && !entityIsPlayer) {
            return false;
        }
        if (!throughWalls.asBool() && !hasLineOfSight) {
            return false;
        }
        if (!showInvisible.asBool() && entityInvisible) {
            return false;
        }
        if (!renderSelf.asBool() && self) {
            return false;
        }
        return true;
    }

    /** Returns the configured ARGB tracer color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective ARGB color for a target distance and health ratio. */
    public int colorFor(double entityDistance, double healthRatio) {
        switch (colorMode.asMode()) {
            case COLOR_RAINBOW:
                return 0xFF000000 | rainbow(entityDistance * 0.05);
            case COLOR_DISTANCE:
                return EspModel.colorForDistance(entityDistance, color.asColor(),
                        farColor.asColor(), distance.asNumber());
            case COLOR_HEALTH:
                double ratio = Math.max(0.0, Math.min(1.0, healthRatio));
                return 0xFF000000 | rainbow(0.33 * ratio);
            default:
                return color.asColor();
        }
    }

    /** Returns the configured tracer width in pixels. */
    public float width() {
        return (float) width.asNumber();
    }

    /** Returns the maximum number of simultaneous tracer targets. */
    public int maxTargets() {
        return limit.asInt();
    }

    /** Returns whether distance fading is requested. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns whether invisible entities are included. */
    public boolean showInvisible() {
        return showInvisible.asBool();
    }

    /** Returns the selected tracer screen origin name. */
    public String tracerOrigin() {
        return origin.asModeName();
    }

    /** Returns whether the tracer starts at the view center rather than the HUD edge. */
    public boolean originAtCrosshair() {
        return origin.asMode() == ORIGIN_CROSSHAIR;
    }

    /** Returns whether tracers should end at entity feet instead of their center. */
    public boolean originAtFeet() {
        return origin.asMode() == ORIGIN_FEET;
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
    }

    /** Returns the alpha-scaled color when fading is enabled, otherwise the plain color. */
    public int colorForFade(double entityDistance, double healthRatio) {
        int base = colorFor(entityDistance, healthRatio);
        if (!fade.asBool()) {
            return base;
        }
        double max = distance.asNumber();
        double clamped = Math.max(0.0, Math.min(1.0, entityDistance / max));
        return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.75));
    }

    private static int rainbow(double phase) {
        float h = (float) (phase - Math.floor(phase));
        float x = h * 6f;
        int r = Math.round(255 * clamp01(Math.abs(x - 3f) - 1f));
        int g = Math.round(255 * clamp01(2f - Math.abs(x - 2f)));
        int b = Math.round(255 * clamp01(2f - Math.abs(x - 4f)));
        return (r << 16) | (g << 8) | b;
    }

    private static float clamp01(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }
}
