package dev.aac.core.modules;

import dev.aac.core.modules.hud.DuelInfoModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Displays names and health values for the current duel. */
public final class DuelInfoModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting showHealth = add(Setting.bool("show_health", true));
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting showNames = add(Setting.bool("show_names", true));
    private final Setting showTitle = add(Setting.bool("show_title", true));
    private final Setting showDifference = add(Setting.bool("show_difference", false));
    private final Setting showBars = add(Setting.bool("show_bars", false));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFF2F4FA));
    private final Setting opacity = add(Setting.number("opacity", 1.0, 0.1, 1.0, 0.05));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));
    private DuelInfoModel model = new DuelInfoModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "duel_info";
    }

    /** Starts a duel and applies the current display settings. */
    public void begin(String youName, String enemyName) {
        syncModel();
        model.begin(youName, enemyName);
    }

    /** Updates both duel health values. */
    public void setHealth(double you, double enemy) {
        model.setHealth(you, enemy);
    }

    /** Returns the duel display lines when this module is enabled. */
    public List<String> lines() {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        syncModel();
        return model.lines();
    }

    /** Clears the current duel and restores model defaults. */
    public void reset() {
        model = new DuelInfoModel();
        syncModel();
    }

    private void syncModel() {
        model.setShowHealth(showHealth.asBool());
        model.setShowNames(showNames.asBool());
        model.setShowTitle(showTitle.asBool());
        model.setShowDifference(showDifference.asBool());
        model.setShowBars(showBars.asBool());
    }

    /** Static mode keeps a visible idle panel between duels. */
    public boolean staticMode() { return "STATIC".equals(mode.asModeName()); }

    public boolean inDuel() { return model.inDuel(); }

    public boolean showHealth() {
        return showHealth.asBool();
    }

    public boolean showNames() {
        return showNames.asBool();
    }

    public boolean showTitle() {
        return showTitle.asBool();
    }

    public boolean showDifference() {
        return showDifference.asBool();
    }

    public boolean showBars() {
        return showBars.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public int color() {
        return color.asColor();
    }

    public double opacity() {
        return opacity.asNumber();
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
