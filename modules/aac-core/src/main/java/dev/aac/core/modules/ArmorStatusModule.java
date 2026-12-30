package dev.aac.core.modules;

import dev.aac.core.modules.hud.ArmorStatusModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Displays equipped armor durability in the HUD. */
public final class ArmorStatusModule extends AacModule {
    private static final int MODE_PERCENT = 0;
    private static final int MODE_BAR = 1;
    private static final int MODE_BOTH = 2;
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH,
            "PERCENT", "BAR", "BOTH"));
    private final Setting showLabels = add(Setting.bool("show_labels", true));
    private final Setting showPercentSign = add(Setting.bool("show_percent_sign", true));
    private final Setting showDurability = add(Setting.bool("show_durability", false));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.bool("color", true));
    private final Setting textColor = add(Setting.color("text_color", 0xFFF2F4FA));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 2, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "armor_status";
    }

    /** Returns armor lines for the selected display mode when this module is enabled. */
    public List<String> lines(ArmorStatusModel model) {
        if (!isEnabled() || model == null) {
            return Collections.emptyList();
        }
        model.setShowLabels(showLabels.asBool());
        model.setShowPercentSign(showPercentSign.asBool());
        model.setShowDurability(showDurability.asBool());
        if (mode.asMode() == MODE_PERCENT) {
            return model.lines(true, false);
        }
        if (mode.asMode() == MODE_BAR) {
            return model.lines(false, true);
        }
        return model.lines(true, true);
    }

    public boolean showLabels() {
        return showLabels.asBool();
    }

    public boolean showPercentSign() {
        return showPercentSign.asBool();
    }

    public boolean showDurability() {
        return showDurability.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public boolean useDurabilityColor() {
        return color.asBool();
    }

    public int textColor() {
        return textColor.asColor();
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
