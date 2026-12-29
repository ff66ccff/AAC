package dev.aac.core.modules;

import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Filters radar targets and configures the HUD radar display. */
public final class RadarModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "CIRCLE", "SQUARE"));
    private final Setting range = add(Setting.number("range", 32.0, 8.0, 128.0, 4.0));
    private final Setting players = add(Setting.bool("players", true));
    private final Setting mobs = add(Setting.bool("mobs", false));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));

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
        return RadarModel.blip(name, playerX, playerY, playerZ, playerYaw, x, y, z,
                range.asNumber(), isPlayer);
    }

    /** Returns whether the radar uses a circular display. */
    public boolean circle() {
        return "CIRCLE".equals(mode.asModeName());
    }
}
