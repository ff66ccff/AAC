package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.TextGuiModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the list of enabled modules in the text HUD. */
public final class TextGuiModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "NORMAL", "COMPACT"));
    private final Setting showCategory = add(Setting.bool("show_category", true));
    private final Setting showCount = add(Setting.bool("show_count", false));
    private final Setting reverse = add(Setting.bool("reverse", false));
    private final Setting sort = add(Setting.mode("sort", 0, "DEFAULT", "ALPHABETICAL", "LENGTH"));
    private final Setting lowercase = add(Setting.bool("lowercase", false));
    private final Setting animate = add(Setting.bool("animate", false));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF7C8CFF));
    private final Setting colorMode = add(Setting.mode("color_mode", 0, "STATIC", "RAINBOW"));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 2, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));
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
        model.setSortMode(sort.asModeName());
        model.setLowercase(lowercase.asBool());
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

    public String sortMode() {
        return sort.asModeName();
    }

    public boolean lowercase() {
        return lowercase.asBool();
    }

    public boolean showCount() { return showCount.asBool(); }

    public boolean animate() {
        return animate.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public String colorMode() {
        return colorMode.asModeName();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int offsetX() {
        return offsetX.asInt();
    }

    public int offsetY() {
        return offsetY.asInt();
    }

    public int fontSize() {
        return fontSize.asInt();
    }
}
