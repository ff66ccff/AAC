package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides the key-trigger decision for disabling all modules. */
public final class PanicModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "TOGGLE", "HOLD"));
    private final Setting fade = add(Setting.bool("fade", true));
    private final Setting fadeSeconds = add(
            Setting.number("fade_seconds", 0.3, 0.0, 2.0, 0.1));
    private final Setting hideModules = add(Setting.bool("hide_modules", true));
    private final Setting restoreModules = add(Setting.bool("restore_modules", false));
    private final Setting emergencyKeys = add(Setting.key("emergency_keys", -1));
    private final Setting notify = add(Setting.bool("notify", false));
    private final Setting closeScreen = add(Setting.bool("close_screen", true));
    private boolean triggered;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "panic";
    }

    /** Returns whether the current key state should trigger the panic action. */
    public boolean shouldDisableAll(boolean keyPressed, boolean keyWasPressed,
                                    boolean panicActive, GameApi game) {
        boolean shouldTrigger;
        if ("HOLD".equals(mode.asModeName())) {
            shouldTrigger = keyPressed && !panicActive;
        } else {
            shouldTrigger = keyPressed && !keyWasPressed;
        }
        triggered = shouldTrigger;
        if (shouldTrigger && notify.asBool() && game != null) {
            try {
                game.notify("Panic triggered");
            } catch (RuntimeException | LinkageError | AssertionError ignored) {
                // Display failures cannot veto an emergency shutdown.
            }
        }
        return shouldTrigger;
    }

    /** Returns the fade setting. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns the fade duration in seconds. */
    public double fadeSeconds() {
        return fadeSeconds.asNumber();
    }

    /** Returns whether module list entries should be hidden after panic. */
    public boolean hideModules() {
        return hideModules.asBool();
    }

    /** Returns whether previously enabled modules should be restored after panic. */
    public boolean restoreModules() {
        return restoreModules.asBool();
    }

    /** Returns the torture/emergency key code, or -1 when unset. */
    public int emergencyKey() {
        return emergencyKeys.asKey();
    }

    /** Returns whether the current screen should be closed on panic. */
    public boolean closeScreen() {
        return closeScreen.asBool();
    }

    boolean wasTriggered() {
        return triggered;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        triggered = false;
    }

    @Override
    protected void onDisable() {
        triggered = false;
    }
}
