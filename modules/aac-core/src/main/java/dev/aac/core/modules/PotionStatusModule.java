package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures the potion status HUD display. */
public final class PotionStatusModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "TEXT", "ICON"));
    private final Setting showDuration = add(Setting.bool("show_duration", true));
    private final Setting showAmplifier = add(Setting.bool("show_amplifier", true));
    private final Setting sortByDuration = add(Setting.bool("sort_by_duration", false));
    private final Setting maxEffects = add(Setting.number("max_effects", 16, 1, 16, 1));
    private final Setting ambient = add(Setting.bool("ambient", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF9AA9FF));
    private final Setting colorMode = add(Setting.mode("color_mode", 0, "STATIC", "POTION", "RAINBOW"));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "potion_status";
    }

    /** Builds potion status lines when the module is enabled. */
    public List<String> lines(PotionStatusModel model) {
        if (!isEnabled() || model == null) {
            return Collections.emptyList();
        }
        model.setShowAmplifier(showAmplifier.asBool());
        model.setSortByDuration(sortByDuration.asBool());
        model.setMaxEffects(maxEffects.asInt());
        return model.lines(showDuration.asBool(), ambient.asBool());
    }

    /** Returns whether ambient potion effects should be shown. */
    public boolean showAmbient() {
        return ambient.asBool();
    }

    public boolean showDuration() {
        return showDuration.asBool();
    }

    public boolean showAmplifier() {
        return showAmplifier.asBool();
    }

    public boolean sortByDuration() {
        return sortByDuration.asBool();
    }

    public int maxEffects() {
        return maxEffects.asInt();
    }

    public double scale() {
        return scale.asNumber();
    }

    public int color() {
        return color.asColor();
    }

    public String colorMode() {
        return colorMode.asModeName();
    }

    public String iconMode() {
        return mode.asModeName();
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
