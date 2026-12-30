package dev.aac.core.modules;

import dev.aac.core.modules.hud.CoordsFpsModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures the coordinates and frame rate HUD display. */
public final class CoordsFpsModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting showCoords = add(Setting.bool("show_coords", true));
    private final Setting showFps = add(Setting.bool("show_fps", true));
    private final Setting showDirection = add(Setting.bool("show_direction", true));
    private final Setting showPing = add(Setting.bool("show_ping", false));
    private final Setting showLabels = add(Setting.bool("show_labels", true));
    private final Setting coordsFormat = add(Setting.mode("coords_format", 0, "DECIMAL", "INTEGER"));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFF2F4FA));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));
    private final CoordsFpsModel model = new CoordsFpsModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "coords_fps";
    }

    /** Returns the configured HUD lines when this module is enabled. */
    public List<String> lines(double x, double y, double z, float yaw, int fps) {
        return lines(x, y, z, yaw, fps, -1);
    }

    /** Returns configured HUD lines with an optional ping value. */
    public List<String> lines(double x, double y, double z, float yaw, int fps, int ping) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        model.setShowCoords(showCoords.asBool());
        model.setShowFps(showFps.asBool());
        model.setShowDirection(showDirection.asBool());
        model.setShowPing(showPing.asBool());
        model.setShowLabels(showLabels.asBool());
        model.setCoordsFormat(coordsFormat.asModeName());
        return model.lines(x, y, z, yaw, fps, ping);
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }

    public boolean showPing() {
        return showPing.asBool();
    }

    public boolean showLabels() {
        return showLabels.asBool();
    }

    public String coordsFormat() {
        return coordsFormat.asModeName();
    }

    public double scale() {
        return scale.asNumber();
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
