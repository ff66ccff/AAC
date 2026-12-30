package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures the hitbox overlay and its pure rendering decisions. */
public final class HitboxesModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_EXPAND = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_EXPAND, "NORMAL", "EXPAND"));
    private final Setting expand = add(Setting.number("expand", 0.1, 0.0, 0.5, 0.01)
            .visibleWhen(() -> mode.asMode() == MODE_EXPAND));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting color = add(Setting.color("color", 0xFFFF0000));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));
    private final Setting showInvisible = add(Setting.bool("show_invisible", false));
    private final Setting drawOutline = add(Setting.bool("outline", true));
    private final Setting drawFill = add(Setting.bool("fill", false));
    private final Setting opacity = add(Setting.number("opacity", 0.25, 0.05, 1.0, 0.05)
            .visibleWhen(() -> drawFill.asBool()));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));

    public boolean throughWalls() { return throughWalls.asBool(); }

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
        return shouldDraw(isPlayer, hasLineOfSight, false);
    }

    /** Returns whether an entity passes visibility filters including invisibility. */
    public boolean shouldDraw(boolean isPlayer, boolean hasLineOfSight, boolean invisible) {
        if (!isEnabled()) {
            return false;
        }
        if (playersOnly.asBool() && !isPlayer) {
            return false;
        }
        if (!throughWalls.asBool() && !hasLineOfSight) {
            return false;
        }
        if (!showInvisible.asBool() && invisible) {
            return false;
        }
        return true;
    }

    /** Returns whether hitbox outlines are drawn. */
    public boolean outline() {
        return drawOutline.asBool();
    }

    /** Returns whether hitbox faces are filled. */
    public boolean fill() {
        return drawFill.asBool();
    }

    /** Returns the configured outline width. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns the configured fill color with opacity applied. */
    public int fillColor() {
        return ColorUtil.multiplyAlpha(color.asColor(), (float) opacity.asNumber());
    }

    /** Returns whether invisible entities are included. */
    public boolean showInvisible() {
        return showInvisible.asBool();
    }
}
