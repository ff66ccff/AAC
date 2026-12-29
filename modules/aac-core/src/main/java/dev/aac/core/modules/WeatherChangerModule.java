package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides the selected client-side weather for the game bridge. */
public final class WeatherChangerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "CLEAR", "RAIN", "THUNDER"));
    private final Setting override = add(Setting.bool("override", true));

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
            case "RAIN": return 10;
            case "THUNDER": return 20;
            default: return 0;
        }
    }

    /** Returns whether the game bridge should override the world's weather. */
    public boolean overridesWeather() {
        return isEnabled() && override.asBool();
    }
}
