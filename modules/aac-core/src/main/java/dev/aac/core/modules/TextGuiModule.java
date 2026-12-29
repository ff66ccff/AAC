package dev.aac.core.modules;

import dev.aac.core.modules.hud.TextGuiModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the list of enabled modules in the text HUD. */
public final class TextGuiModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "NORMAL", "COMPACT"));
    private final Setting showCategory = add(Setting.bool("show_category", true));
    private final Setting showCount = add(Setting.bool("show_count", false));
    private final Setting reverse = add(Setting.bool("reverse", false));
    private final Setting color = add(Setting.color("color", 0xFF7C8CFF));
    private final TextGuiModel model = new TextGuiModel(
            showCategory.asBool(), showCount.asBool(), reverse.asBool());

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "text_gui";
    }

    /** Applies the current display settings and returns the text HUD model. */
    public TextGuiModel model() {
        model.setShowCategory(showCategory.asBool());
        model.setShowCount(showCount.asBool());
        model.setReverse(reverse.asBool());
        return model;
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether the compact layout is selected. */
    public boolean compact() {
        return "COMPACT".equals(mode.asModeName());
    }
}
