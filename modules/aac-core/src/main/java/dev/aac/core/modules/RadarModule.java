package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Filters radar targets and configures the HUD radar display. */
public final class RadarModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "CIRCLE", "SQUARE"));
    private final Setting range = add(Setting.number("range", 32.0, 8.0, 128.0, 4.0));
    private final Setting players = add(Setting.bool("players", true));
    private final Setting mobs = add(Setting.bool("mobs", false));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting rotate = add(Setting.bool("rotate_with_player", true));
    private final Setting showTracers = add(Setting.bool("show_tracers", false));
    private final Setting showCrosshair = add(Setting.bool("show_crosshair", true));
    private final Setting showNames = add(Setting.bool("show_names", false));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting dotSize = add(Setting.number("dot_size", 3, 1, 8, 1));
    private final Setting anchor = add(Setting.mode("anchor", 7, ANCHORS));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "radar";
    }

    /** Returns a blip for a visible target, or null if disabled, filtered or out of range. */
    public RadarModel.Blip blip(String name, double playerX, double playerY, double playerZ,
                                float playerYaw, double x, double y, double z, boolean isPlayer) {
        if (!isEnabled() || !(isPlayer ? players : mobs).asBool()) {
            return null;
        }
        float yaw = rotate.asBool() ? playerYaw : 0.0f;
        return RadarModel.blip(name, playerX, playerY, playerZ, yaw, x, y, z,
                range.asNumber(), isPlayer);
    }

    /** Returns whether the radar uses a circular display. */
    public boolean circle() {
        return "CIRCLE".equals(mode.asModeName());
    }

    public boolean rotate() {
        return rotate.asBool();
    }

    public boolean showTracers() {
        return showTracers.asBool();
    }

    public boolean showCrosshair() {
        return showCrosshair.asBool();
    }

    public boolean showNames() {
        return showNames.asBool();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public int dotSize() {
        return dotSize.asInt();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public double range() {
        return range.asNumber();
    }

    public double scale() {
        return scale.asNumber();
    }
}
