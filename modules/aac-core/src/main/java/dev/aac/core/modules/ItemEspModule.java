package dev.aac.core.modules;

import dev.aac.core.modules.render.ItemEspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures which dropped items are visible to item ESP. */
public final class ItemEspModule extends AacModule {
    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;

    private final Setting mode = add(Setting.mode("mode", 0, "VALUABLE", "ALL"));
    private final Setting distance = add(Setting.number("distance", 32.0, 4.0, 96.0, 4.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting color = add(Setting.color("color", 0xFFFFFF00));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC, "STATIC", "RAINBOW"));
    private final Setting limit = add(Setting.number("limit", 128.0, 1.0, 512.0, 1.0));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting showCount = add(Setting.bool("show_count", true));
    private final Setting showName = add(Setting.bool("show_name", true));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "item_esp";
    }

    /** Returns whether an item passes the enabled, distance and mode filters. */
    public boolean shouldShow(String itemId, double itemDistance) {
        if (!isEnabled() || Double.isNaN(itemDistance) || itemDistance <= 0.0
                || itemDistance > distance.asNumber()) {
            return false;
        }
        if ("ALL".equals(mode.asModeName())) {
            return ItemEspModel.shouldShow(itemId, true, false);
        }
        return ItemEspModel.shouldShow(itemId, false, true);
    }

    /** Returns the configured ESP color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective ESP color for an item at a distance. */
    public int colorFor(String itemId, double itemDistance) {
        int base;
        if (colorMode.asMode() == COLOR_RAINBOW) {
            double phase = (itemId == null ? 0.0 : (itemId.hashCode() % 360) / 360.0);
            base = 0xFF000000 | rainbow(phase);
        } else {
            base = color.asColor();
        }
        if (fade.asBool()) {
            double clamped = Math.max(0.0, Math.min(1.0, itemDistance / distance.asNumber()));
            return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.75));
        }
        return base;
    }

    /** Returns whether a tracer line is drawn from the screen bottom to each item. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the configured maximum distance. */
    public double distance() {
        return distance.asNumber();
    }

    /** Returns the maximum number of item markers. */
    public int limit() {
        return limit.asInt();
    }

    /** Returns whether distance fading is enabled. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns whether item stack counts are displayed. */
    public boolean showCount() {
        return showCount.asBool();
    }

    /** Returns whether item names are displayed. */
    public boolean showName() {
        return showName.asBool();
    }

    /** Returns whether items are rendered through walls. */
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
