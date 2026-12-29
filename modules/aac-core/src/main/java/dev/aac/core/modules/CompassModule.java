package dev.aac.core.modules;

import dev.aac.core.modules.hud.CompassModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides headings and target positions for the HUD compass. */
public final class CompassModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "BAR", "TEXT"));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting markers = add(Setting.bool("markers", true));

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
        return isEnabled() ? CompassModel.header(yaw) : "";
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
}
