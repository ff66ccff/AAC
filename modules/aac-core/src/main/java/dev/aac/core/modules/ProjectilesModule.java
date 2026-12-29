package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Configures projectile ESP rendering and filters projectiles by type and distance. */
public final class ProjectilesModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "LINE", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting color = add(Setting.color("color", 0xFFFFAA00));
    private final Setting arrows = add(Setting.bool("arrows", true));
    private final Setting throwables = add(Setting.bool("throwables", true));
    private final Setting pearls = add(Setting.bool("pearls", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "projectiles";
    }

    /** Returns whether the named projectile should be drawn at the given distance. */
    public boolean shouldDraw(String entityName, double entityDistance) {
        if (!isEnabled() || entityName == null || entityDistance <= 0.0
                || entityDistance > distance.asNumber()) {
            return false;
        }
        String name = entityName.toLowerCase(Locale.ROOT);
        if (name.contains("arrow")) {
            return arrows.asBool();
        }
        if (name.contains("snowball") || name.contains("egg")) {
            return throwables.asBool();
        }
        if (name.contains("pearl")) {
            return pearls.asBool();
        }
        return false;
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether the selected mode includes a box. */
    public boolean drawBox() {
        String selected = mode.asModeName();
        return "BOX".equals(selected) || "BOTH".equals(selected);
    }

    /** Returns whether the selected mode includes a line. */
    public boolean drawLine() {
        String selected = mode.asModeName();
        return "LINE".equals(selected) || "BOTH".equals(selected);
    }
}
