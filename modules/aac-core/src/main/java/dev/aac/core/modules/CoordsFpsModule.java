package dev.aac.core.modules;

import dev.aac.core.modules.hud.CoordsFpsModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures the coordinates and frame rate HUD display. */
public final class CoordsFpsModule extends AacModule {
    private final Setting showCoords = add(Setting.bool("show_coords", true));
    private final Setting showFps = add(Setting.bool("show_fps", true));
    private final Setting showDirection = add(Setting.bool("show_direction", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFF2F4FA));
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
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        model.setShowCoords(showCoords.asBool());
        model.setShowFps(showFps.asBool());
        model.setShowDirection(showDirection.asBool());
        return model.lines(x, y, z, yaw, fps);
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }
}
