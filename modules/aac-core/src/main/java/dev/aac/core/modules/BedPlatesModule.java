package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures bed defense plate rendering. */
public final class BedPlatesModule extends AacModule {
    private static final int MODE_SIMPLE = 0;
    private static final int MODE_DETAILED = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_DETAILED, "SIMPLE", "DETAILED"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 128.0, 8.0));
    private final Setting text = add(Setting.bool("text", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting opacity = add(Setting.number("opacity", 0.5, 0.0, 1.0, 0.05)
            .visibleWhen(() -> background.asBool()));
    private final Setting color = add(Setting.color("color", 0xFF55FFFF));
    private final Setting showDistance = add(Setting.bool("show_distance", true));
    private final Setting maxCount = add(Setting.number("max_count", 8.0, 1.0, 64.0, 1.0));
    private final Setting outline = add(Setting.bool("outline", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "bed_plates";
    }

    /** Returns whether a bed plate at the given distance should be shown. */
    public boolean shouldShow(double distance) {
        if (!isEnabled() || Double.isNaN(distance) || distance <= 0.0
                || distance > this.distance.asNumber()) {
            return false;
        }
        return true;
    }

    /** Returns whether detailed plate information is enabled. */
    public boolean detailed() {
        return mode.asMode() == MODE_DETAILED;
    }

    /** Returns whether plate text should be rendered. */
    public boolean showText() {
        return text.asBool();
    }

    /** Returns the plate scale multiplier. */
    public float scale() {
        return (float) scale.asNumber();
    }

    /** Returns whether a background panel is requested. */
    public boolean background() {
        return background.asBool();
    }

    /** Returns the background opacity in [0, 1]. */
    public float backgroundOpacity() {
        return (float) opacity.asNumber();
    }

    /** Returns the configured plate ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether distance labels are shown on plates. */
    public boolean showDistance() {
        return showDistance.asBool();
    }

    /** Returns the maximum number of rendered bed plates. */
    public int maxCount() {
        return maxCount.asInt();
    }

    /** Returns whether plate outlines are drawn. */
    public boolean outline() {
        return outline.asBool();
    }
}
