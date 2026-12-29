package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures ESP rendering and filters entities by type and distance. */
public final class PlayerEspModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "OUTLINE", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final Setting maxDistance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));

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

    /** Returns the inclusive maximum drawing distance. */
    public double distance() {
        return maxDistance.asNumber();
    }
}
