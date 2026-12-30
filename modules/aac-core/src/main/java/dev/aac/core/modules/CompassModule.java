package dev.aac.core.modules;

import dev.aac.core.modules.hud.CompassModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides headings and target positions for the HUD compass. */
public final class CompassModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "BAR", "TEXT"));
    private final Setting showDegrees = add(Setting.bool("show_degrees", true));
    private final Setting showTicks = add(Setting.bool("show_ticks", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting markers = add(Setting.bool("markers", true));
    private final Setting markerColor = add(Setting.color("marker_color", 0xFFFF5555));
    private final Setting color = add(Setting.color("color", 0xFFF2F4FA));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "compass";
    }

    /** Returns the heading label, or an empty string while disabled. */
    public String header(float yaw) {
        if (!isEnabled()) {
            return "";
        }
        if (showDegrees.asBool()) {
            return CompassModel.header(yaw);
        }
        return "Facing " + CompassModel.cardinal(yaw);
    }

    /** Returns the target position across the given width, or null while disabled. */
    public float[] marker(float playerYaw, float targetYaw, float width) {
        return isEnabled() ? CompassModel.markerPosition(playerYaw, targetYaw, width) : null;
    }

    /** Returns whether the compass uses bar mode. */
    public boolean isBar() {
        return "BAR".equals(mode.asModeName());
    }

    /** Returns whether the HUD should display target markers. */
    public boolean showMarkers() {
        return markers.asBool();
    }

    public boolean showDegrees() {
        return showDegrees.asBool();
    }

    public boolean showTicks() {
        return showTicks.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public int markerColor() {
        return markerColor.asColor();
    }

    public int color() {
        return color.asColor();
    }

    public double opacity() {
        return opacity.asNumber();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int offsetX() {
        return offsetX.asInt();
    }

    public int offsetY() {
        return offsetY.asInt();
    }

    public int fontSize() {
        return fontSize.asInt();
    }
}
