package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the color used for normal and recently hit targets. */
public final class HitColorModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_CUSTOM = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_CUSTOM, "NORMAL", "CUSTOM"));
    private final Setting color = add(Setting.color("color", 0xFFFF3333));
    private final Setting hurtColor = add(Setting.color("hurt_color", 0xFFFFAA00));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "hit_color";
    }

    /** Returns the overlay color, or -1 when this module does not override it. */
    public int colorFor(boolean recentlyHit) {
        if (!isEnabled() || mode.asMode() == MODE_NORMAL) {
            return -1;
        }
        return recentlyHit ? hurtColor.asColor() : color.asColor();
    }
}
