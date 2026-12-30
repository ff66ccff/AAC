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
    private final Setting separateOutline = add(Setting.bool("separate_outline", false));
    private final Setting outlineColorSetting = add(Setting.color("outline_color", 0xFF00FFFF)
            .visibleWhen(() -> separateOutline.asBool()));
    private final Setting sideOnly = add(Setting.bool("side_only", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));
    private final Setting smooth = add(Setting.bool("smooth", false));
    private final Setting smoothTime = add(Setting.number("smooth_time", 150.0, 0.0, 1000.0, 50.0)
            .visibleWhen(() -> smooth.asBool()));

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
        return separateOutline.asBool() ? outlineColorSetting.asColor() : color.asColor();
    }

    /** Returns the configured fill color with opacity applied. */
    public int fillColor() {
        return ColorUtil.multiplyAlpha(color.asColor(), (float) opacity.asNumber());
    }

    /** Returns the configured outline width. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns whether only the targeted block face is highlighted. */
    public boolean sideOnly() {
        return sideOnly.asBool();
    }

    /** Returns whether the overlay ignores occlusion. */
    public boolean throughWalls() {
        return throughWalls.asBool();
    }

    /** Returns whether smooth position transitions are enabled. */
    public boolean smooth() {
        return smooth.asBool();
    }

    /** Returns the smooth transition duration in milliseconds. */
    public long smoothTimeMs() {
        return Math.round(smoothTime.asNumber());
    }
}
