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
    private final Setting onlyInWorld = add(Setting.bool("only_in_world", true));
    private final Setting clientOnly = add(Setting.bool("client_only", true));
    private final Setting onlyWhileRaining = add(Setting.bool("only_while_raining", false));
    private final Setting timeSpeed = add(Setting.number("time_speed", 0.0, 0.0, 20.0, 0.5));
    private final Setting condition = add(
            Setting.mode("condition", 0, "NONE", "RAINING", "NIGHT"));
    private final Setting restoreOnDisable = add(Setting.bool("restore_on_disable", true));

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

    /** Returns whether the time override should only apply inside a world. */
    public boolean onlyInWorld() {
        return onlyInWorld.asBool();
    }

    /** Returns whether the override must stay client-side. */
    public boolean clientOnly() {
        return clientOnly.asBool();
    }

    /** Returns whether the override should only apply while it is raining. */
    public boolean onlyWhileRaining() {
        return onlyWhileRaining.asBool();
    }

    /** Returns the optional time advance speed multiplier (0 disables advancing). */
    public double timeSpeed() {
        return timeSpeed.asNumber();
    }

    /** Returns the configured activation condition. */
    public String condition() {
        return condition.asModeName();
    }

    /** Returns whether the original world time should be restored on disable. */
    public boolean restoreOnDisable() {
        return restoreOnDisable.asBool();
    }
}
