package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures block overlay rendering decisions. */
public final class BlockOverlayModule extends AacModule {
    private static final int MODE_OUTLINE = 0;
    private static final int MODE_FILL = 1;
    private static final int MODE_BOTH = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH,
            "OUTLINE", "FILL", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFF00FFFF));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));
    private final Setting opacity = add(Setting.number("opacity", 0.35, 0.05, 1.0, 0.05));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "block_overlay";
    }

    /** Returns whether the block outline should be drawn. */
    public boolean drawOutline() {
        return mode.asMode() == MODE_OUTLINE || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether the block fill should be drawn. */
    public boolean drawFill() {
        return mode.asMode() == MODE_FILL || mode.asMode() == MODE_BOTH;
    }

    /** Returns the configured outline color. */
    public int outlineColor() {
        return color.asColor();
    }

    /** Returns the configured fill color with opacity applied. */
    public int fillColor() {
        return ColorUtil.multiplyAlpha(color.asColor(), (float) opacity.asNumber());
    }

    /** Returns the configured outline width. */
    public float lineWidth() {
        return (float) width.asNumber();
    }
}
