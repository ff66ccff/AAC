package dev.aac.core.modules;

import dev.aac.core.modules.hud.DuelInfoModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Displays names and health values for the current duel. */
public final class DuelInfoModule extends AacModule {
    private final Setting showHealth = add(Setting.bool("show_health", true));
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private DuelInfoModel model = new DuelInfoModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "duel_info";
    }

    /** Starts a duel and applies the current health visibility setting. */
    public void begin(String youName, String enemyName) {
        model.setShowHealth(showHealth.asBool());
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
        model.setShowHealth(showHealth.asBool());
        return model.lines();
    }

    /** Clears the current duel and restores model defaults. */
    public void reset() {
        model = new DuelInfoModel();
    }
}
