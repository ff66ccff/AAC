package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls how negative status effects are presented. */
public final class AntiDebuffModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "HIDE", "TINT"));
    private final Setting color = add(Setting.color("color", 0xFFAA00AA));
    private final Setting keepStrength = add(Setting.bool("keep_strength", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "anti_debuff";
    }

    /** Returns whether the named effect should be hidden. */
    public boolean shouldHide(String effectName, boolean isPositive) {
        if (!isEnabled() || isPositive || effectName == null) {
            return false;
        }
        if (keepStrength.asBool() && "strength".equalsIgnoreCase(effectName)) {
            return false;
        }
        return true;
    }

    /** Returns the configured tint color. */
    public int tint() {
        return color.asColor();
    }
}
