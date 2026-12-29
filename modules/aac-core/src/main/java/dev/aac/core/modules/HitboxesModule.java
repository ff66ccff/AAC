package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the hitbox overlay and its pure rendering decisions. */
public final class HitboxesModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_EXPAND = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_EXPAND, "NORMAL", "EXPAND"));
    private final Setting expand = add(Setting.number("expand", 0.1, 0.0, 0.5, 0.01)
            .visibleWhen(() -> mode.asMode() == MODE_EXPAND));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting color = add(Setting.color("color", 0xFFFF0000));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "hitboxes";
    }

    /** Returns the configured expansion, or zero when expansion is inactive. */
    public float expandAmount() {
        if (!isEnabled() || mode.asMode() != MODE_EXPAND) {
            return 0.0f;
        }
        return (float) expand.asNumber();
    }

    /** Returns the configured ARGB hitbox color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether an entity should be included in the overlay. */
    public boolean shouldDraw(boolean isPlayer, boolean hasLineOfSight) {
        if (!isEnabled()) {
            return false;
        }
        if (playersOnly.asBool() && !isPlayer) {
            return false;
        }
        return true;
    }
}
