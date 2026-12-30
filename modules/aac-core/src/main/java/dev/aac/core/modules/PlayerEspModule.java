package dev.aac.core.modules;

import dev.aac.core.modules.render.EspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures ESP rendering and filters entities by type and distance. */
public final class PlayerEspModule extends AacModule {
    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;
    private static final int COLOR_HEALTH = 2;
    private static final int COLOR_DISTANCE = 3;

    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "OUTLINE", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final Setting maxDistance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC,
            "STATIC", "RAINBOW", "HEALTH", "DISTANCE"));
    private final Setting farColor = add(Setting.color("far_color", 0xFFFF0000)
            .visibleWhen(() -> colorMode.asMode() == COLOR_DISTANCE));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.05, 1.0, 0.05));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));
    private final Setting showHealth = add(Setting.bool("show_health", false));
    private final Setting showInvisible = add(Setting.bool("show_invisible", false));
    private final Setting renderSelf = add(Setting.bool("render_self", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "player_esp";
    }

    /** Returns whether the enabled module should draw an entity at the given distance. */
    public boolean shouldDraw(boolean isPlayer, double distance) {
        return isEnabled() && distance > 0.0 && distance <= maxDistance.asNumber()
                && (isPlayer || !playersOnly.asBool());
    }

    /** Returns whether an entity passes distance, visibility, line-of-sight and self filters. */
    public boolean shouldDraw(boolean isPlayer, double distance, boolean hasLineOfSight,
                              boolean invisible, boolean self) {
        if (!shouldDraw(isPlayer, distance)) {
            return false;
        }
        if (!throughWalls.asBool() && !hasLineOfSight) {
            return false;
        }
        if (!showInvisible.asBool() && invisible) {
            return false;
        }
        if (!renderSelf.asBool() && self) {
            return false;
        }
        return true;
    }

    /** Returns whether the selected mode includes a box. */
    public boolean drawBox() {
        String selected = mode.asModeName();
        return "BOX".equals(selected) || "BOTH".equals(selected);
    }

    /** Returns whether the selected mode includes an outline. */
    public boolean drawOutline() {
        String selected = mode.asModeName();
        return "OUTLINE".equals(selected) || "BOTH".equals(selected);
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective ARGB color for a target distance and health ratio. */
    public int colorFor(double distance, double healthRatio) {
        int base;
        switch (colorMode.asMode()) {
            case COLOR_RAINBOW:
                base = 0xFF000000 | rainbow(distance * 0.05);
                break;
            case COLOR_HEALTH:
                double ratio = Math.max(0.0, Math.min(1.0, healthRatio));
                base = 0xFF000000 | rainbow(0.33 * ratio);
                break;
            case COLOR_DISTANCE:
                base = EspModel.colorForDistance(distance, color.asColor(),
                        farColor.asColor(), maxDistance.asNumber());
                break;
            default:
                base = color.asColor();
                break;
        }
        float alpha = (float) opacity.asNumber();
        return alpha >= 1.0f ? base : ColorUtil.multiplyAlpha(base, alpha);
    }

    /** Returns the inclusive maximum drawing distance. */
    public double distance() {
        return maxDistance.asNumber();
    }

    /** Returns whether tracers are drawn to players. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the configured ESP scale multiplier. */
    public float scale() {
        return (float) scale.asNumber();
    }

    /** Returns the configured opacity in [0.05, 1]. */
    public float opacity() {
        return (float) opacity.asNumber();
    }

    /** Returns whether health bars or health labels are requested. */
    public boolean showHealth() {
        return showHealth.asBool();
    }

    /** Returns whether invisible entities are included. */
    public boolean showInvisible() {
        return showInvisible.asBool();
    }

    /** Returns whether the local player is rendered. */
    public boolean renderSelf() {
        return renderSelf.asBool();
    }

    /** Returns whether occlusion is ignored. */
    public boolean throughWalls() {
        return throughWalls.asBool();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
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
