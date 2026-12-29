package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Holds tracer rendering options and filters candidate entities. */
public final class EspTracersModule extends AacModule {
    private final Setting color = add(Setting.color("color", 0xFF00FF00));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting throughWalls = add(Setting.bool("through_walls", false));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting width = add(Setting.number("width", 1.5, 0.5, 4.0, 0.5));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "tracers";
    }

    /** Returns whether a candidate entity passes the configured tracer filters. */
    public boolean shouldDraw(double entityDistance, boolean entityIsPlayer, boolean hasLineOfSight) {
        if (!isEnabled() || Double.isNaN(entityDistance) || entityDistance <= 0.0
                || entityDistance > distance.asNumber()) {
            return false;
        }
        if (playersOnly.asBool() && !entityIsPlayer) {
            return false;
        }
        if (!throughWalls.asBool() && !hasLineOfSight) {
            return false;
        }
        return true;
    }

    /** Returns the configured ARGB tracer color. */
    public int color() {
        return color.asColor();
    }
}
