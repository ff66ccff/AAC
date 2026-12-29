package dev.aac.core.modules;

import dev.aac.core.modules.hud.NameTagsModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures entity name tags and builds their visible text lines. */
public final class NametagsModule extends AacModule {
    private final Setting showHealth;
    private final Setting showDistance;
    private final Setting scale;
    private final Setting color;

    /** Registers the name tag settings in display order. */
    public NametagsModule() {
        add(Setting.mode("mode", 0, "DEFAULT", "MINIMAL"));
        showHealth = add(Setting.bool("show_health", true));
        showDistance = add(Setting.bool("show_distance", true));
        scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
        add(Setting.bool("background", true));
        color = add(Setting.color("color", 0xFFFFFFFF));
    }

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "nametags";
    }

    /** Returns the configured name tag lines, or an empty list while disabled. */
    public List<String> lines(String name, double health, double maxHealth, double distance) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        return NameTagsModel.tagLines(name, health, maxHealth, distance,
                showHealth.asBool(), showDistance.asBool(), scale.asNumber());
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }
}
