package dev.aac.core.modules;

import dev.aac.core.modules.render.ChamsModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Configures model chams rendering decisions. */
public final class ChamsModule extends AacModule {
    private static final int MODE_FLAT = 0;
    private static final int MODE_TEXTURED = 1;
    private static final int MODE_WIREFRAME = 2;

    private static final int PASS_BOTH = 0;
    private static final int PASS_VISIBLE = 1;
    private static final int PASS_HIDDEN = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_FLAT,
            "FLAT", "TEXTURED", "WIREFRAME"));
    private final Setting visibleColor = add(Setting.color("visible_color", 0xFF00FFFF));
    private final Setting hiddenColor = add(Setting.color("hidden_color", 0xFFFF0000));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));
    private final Setting pass = add(Setting.mode("pass", PASS_BOTH, "BOTH", "VISIBLE", "HIDDEN"));
    private final Setting renderSelf = add(Setting.bool("render_self", true));
    private final Setting showInvisible = add(Setting.bool("show_invisible", true));
    private final Setting outline = add(Setting.bool("outline", false));
    private final Setting outlineWidth = add(Setting.number("outline_width", 1.5, 0.5, 5.0, 0.5)
            .visibleWhen(() -> outline.asBool()));
    private final Setting fill = add(Setting.bool("fill", true));
    private final Setting distance = add(Setting.number("distance", 128.0, 8.0, 256.0, 4.0));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "chams";
    }

    /** Returns the configured visible color with the opacity applied. */
    public int visibleColor() {
        return colorWithOpacity(visibleColor.asColor());
    }

    /** Returns the configured hidden color with the opacity applied. */
    public int hiddenColor() {
        return colorWithOpacity(hiddenColor.asColor());
    }

    /** Returns whether an entity should be rendered by this module. */
    public boolean shouldRender(boolean isPlayer) {
        if (!isEnabled()) {
            return false;
        }
        if (playersOnly.asBool() && !isPlayer) {
            return false;
        }
        return true;
    }

    /** Returns whether an entity should render with visibility, self, and distance filters. */
    public boolean shouldRender(boolean isPlayer, boolean invisible, boolean self, double entityDistance) {
        if (!shouldRender(isPlayer)) {
            return false;
        }
        if (!renderSelf.asBool() && self) {
            return false;
        }
        if (!showInvisible.asBool() && invisible) {
            return false;
        }
        if (Double.isNaN(entityDistance) || entityDistance <= 0.0
                || entityDistance > distance.asNumber()) {
            return false;
        }
        return true;
    }

    /** Returns the model rendering type selected by the current mode. */
    public ChamsModel.RenderType renderType() {
        switch (mode.asMode()) {
            case MODE_TEXTURED:
                return ChamsModel.RenderType.TEXTURED;
            case MODE_WIREFRAME:
                return ChamsModel.RenderType.WIREFRAME;
            default:
                return ChamsModel.RenderType.FLAT;
        }
    }

    /** Returns whether the visible model pass should be drawn. */
    public boolean renderVisiblePass() {
        return pass.asMode() == PASS_BOTH || pass.asMode() == PASS_VISIBLE;
    }

    /** Returns whether the hidden (through-wall) model pass should be drawn. */
    public boolean renderHiddenPass() {
        return pass.asMode() == PASS_BOTH || pass.asMode() == PASS_HIDDEN;
    }

    /** Returns whether the outline pass is enabled. */
    public boolean outline() {
        return outline.asBool();
    }

    /** Returns the outline width in pixels. */
    public float outlineWidth() {
        return (float) outlineWidth.asNumber();
    }

    /** Returns whether filled model faces are drawn. */
    public boolean fill() {
        return fill.asBool();
    }

    /** Returns the maximum render distance for an entity. */
    public double distance() {
        return distance.asNumber();
    }

    /** Returns the active pass mode name. */
    public String passName() {
        return pass.asModeName();
    }

    private int colorWithOpacity(int color) {
        double value = opacity.asNumber();
        if (value < 1.0) {
            return ColorUtil.multiplyAlpha(color, (float) value);
        }
        return color;
    }
}
