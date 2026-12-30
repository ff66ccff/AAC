package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides the selected client-side weather for the game bridge. */
public final class WeatherChangerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "CLEAR", "RAIN", "THUNDER"));
    private final Setting override = add(Setting.bool("override", true));
    private final Setting rainIntensity = add(
            Setting.number("rain_intensity", 10.0, 1.0, 10.0, 1.0));
    private final Setting onlyInWorld = add(Setting.bool("only_in_world", true));
    private final Setting clientOnly = add(Setting.bool("client_only", true));
    private final Setting restoreOnDisable = add(Setting.bool("restore_on_disable", true));
    private final Setting showParticles = add(Setting.bool("show_particles", true));
    private final Setting playSound = add(Setting.bool("play_sound", true));
    private final Setting smoothTransition = add(Setting.bool("smooth_transition", false));

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "weather_changer";
    }

    /**
     * Returns an approximate Minecraft weather strength of 0 for clear skies,
     * 10 for rain, or 20 for thunder. Returns -1 when disabled.
     */
    public int rainStrength() {
        if (!isEnabled()) {
            return -1;
        }
        switch (mode.asModeName()) {
            case "RAIN": return (int) rainIntensity.asNumber();
            case "THUNDER": return 20;
            default: return 0;
        }
    }

    /** Returns whether the game bridge should override the world's weather. */
    public boolean overridesWeather() {
        return isEnabled() && override.asBool();
    }

    /** Returns whether the weather override should only apply inside a world. */
    public boolean onlyInWorld() {
        return onlyInWorld.asBool();
    }

    /** Returns whether the override must stay client-side. */
    public boolean clientOnly() {
        return clientOnly.asBool();
    }

    /** Returns whether the original world weather should be restored on disable. */
    public boolean restoreOnDisable() {
        return restoreOnDisable.asBool();
    }

    /** Returns whether weather particles should be rendered. */
    public boolean showParticles() {
        return showParticles.asBool();
    }

    /** Returns whether weather sounds should be played. */
    public boolean playSound() {
        return playSound.asBool();
    }

    /** Returns whether weather changes should blend smoothly. */
    public boolean smoothTransition() {
        return smoothTransition.asBool();
    }
}
