package dev.aac.core.modules;

import dev.aac.core.modules.hud.ArmorStatusModel;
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

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH,
            "PERCENT", "BAR", "BOTH"));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.bool("color", true));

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
        if (mode.asMode() == MODE_PERCENT) {
            return model.lines(true, false);
        }
        if (mode.asMode() == MODE_BAR) {
            return model.lines(false, true);
        }
        return model.lines(true, true);
    }
}
