package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.combat.ClickDelayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the randomized delay between consecutive clicks. */
public final class NoClickDelayModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting minClicks = add(Setting.number("min_clicks", 8, 1, 30, 1));
    private final Setting maxClicks = add(Setting.number("max_clicks", 12, 1, 30, 1));
    private final Setting enabledDelay = add(Setting.bool("enabled_delay", true));
    private final ClickDelayModel model = new ClickDelayModel();

    /** Creates the module with its default click delay settings. */
    public NoClickDelayModule() {
        syncModel();
    }

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "no_click_delay";
    }

    /** Replaces the model's random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        model.setRngForTests(rng);
    }

    /** Returns whether a click is allowed at the given time. */
    public boolean canClick(long nanoTime) {
        syncModel();
        return !isEnabled() || !enabledDelay.asBool() || model.canClick(nanoTime);
    }

    /** Records an allowed click, or passes it through when delay enforcement is inactive. */
    public boolean onClick(long nanoTime) {
        syncModel();
        return !isEnabled() || !enabledDelay.asBool() || model.onClick(nanoTime);
    }

    /** Returns the remaining cooldown in milliseconds. */
    public int clicksUntilNext(long nanoTime) {
        syncModel();
        return !isEnabled() || !enabledDelay.asBool() ? 0 : model.clicksUntilNext(nanoTime);
    }

    @Override
    protected void onEnable() {
        syncModel();
    }

    @Override
    protected void onDisable() {
        model.reset();
    }

    private void syncModel() {
        model.setRange(minClicks.asInt(), maxClicks.asInt());
        model.setEnabled(enabledDelay.asBool());
    }
}
