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

    private final Setting mode = add(Setting.mode("mode", MODE_FLAT,
            "FLAT", "TEXTURED", "WIREFRAME"));
    private final Setting visibleColor = add(Setting.color("visible_color", 0xFF00FFFF));
    private final Setting hiddenColor = add(Setting.color("hidden_color", 0xFFFF0000));
    private final Setting playersOnly = add(Setting.bool("players_only", true));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));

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

    private int colorWithOpacity(int color) {
        double value = opacity.asNumber();
        if (value < 1.0) {
            return ColorUtil.multiplyAlpha(color, (float) value);
        }
        return color;
    }
}
