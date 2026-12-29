package dev.aac.core.modules;

import dev.aac.core.modules.hud.TargetIndicatorModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Holds display settings for the target indicator. */
public final class TargetIndicatorModule extends AacModule {
    private final Setting showHealth = add(Setting.bool("show_health", true));
    private final Setting showDistance = add(Setting.bool("show_distance", true));
    private final Setting showDirection = add(Setting.bool("show_direction", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final TargetIndicatorModel model = new TargetIndicatorModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "target_indicator";
    }

    /** Returns the model synchronized with the current display settings. */
    public TargetIndicatorModel model() {
        model.setShowHealth(showHealth.asBool());
        model.setShowDistance(showDistance.asBool());
        model.setShowDirection(showDirection.asBool());
        model.setScale(scale.asNumber());
        return model;
    }

    /** Returns the configured ARGB indicator color. */
    public int color() {
        return color.asColor();
    }
}
