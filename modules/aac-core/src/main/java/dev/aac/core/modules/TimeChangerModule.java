package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects a preset or custom world time for the game bridge. */
public final class TimeChangerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "DAY", "SUNSET", "NIGHT", "CUSTOM"));
    private final Setting time = add(Setting.number("time", 6000, 0, 24000, 500)
            .visibleWhen(() -> "CUSTOM".equals(mode.asModeName())));
    private final Setting override = add(Setting.bool("override", true));

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "time_changer";
    }

    /** Returns the selected time in ticks, or -1 while disabled. */
    public int worldTime() {
        if (!isEnabled()) {
            return -1;
        }
        switch (mode.asModeName()) {
            case "SUNSET":
                return 12000;
            case "NIGHT":
                return 18000;
            case "CUSTOM":
                return (int) time.asNumber();
            default:
                return 1000;
        }
    }

    /** Returns whether the bridge should override the world time. */
    public boolean overridesTime() {
        return isEnabled() && override.asBool();
    }
}
