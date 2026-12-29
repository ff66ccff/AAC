package dev.aac.core.modules;

import dev.aac.core.modules.hud.ReachDisplayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Displays the latest attack reach measurement in the HUD. */
public final class ReachDisplayModule extends AacModule {
    private final Setting showSeconds = add(Setting.bool("show_seconds", true));
    private final Setting fadeSeconds = add(Setting.number("fade_seconds", 2.0, 0.5, 10.0, 0.5));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFFFFFF));
    private final ReachDisplayModel delegate = new ReachDisplayModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "reach_display";
    }

    /** Returns the current reach line, or an empty string while disabled. */
    public String line(long nanoTime) {
        if (!isEnabled()) {
            return "";
        }
        delegate.setShowSeconds(showSeconds.asBool());
        delegate.setFadeSeconds(fadeSeconds.asNumber());
        return delegate.line(nanoTime);
    }

    /** Records an attack reach measurement. */
    public void onAttack(double distance, long nanoTime) {
        delegate.onAttack(distance, nanoTime);
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }
}
