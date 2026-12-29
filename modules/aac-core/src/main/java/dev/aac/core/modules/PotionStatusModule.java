package dev.aac.core.modules;

import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Collections;
import java.util.List;

/** Configures the potion status HUD display. */
public final class PotionStatusModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "TEXT", "ICON"));
    private final Setting showDuration = add(Setting.bool("show_duration", true));
    private final Setting ambient = add(Setting.bool("ambient", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));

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
        return model.lines(showDuration.asBool());
    }

    /** Returns whether ambient potion effects should be shown. */
    public boolean showAmbient() {
        return ambient.asBool();
    }
}