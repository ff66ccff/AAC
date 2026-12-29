package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides the key-trigger decision for disabling all modules. */
public final class PanicModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "TOGGLE", "HOLD"));
    private final Setting fade = add(Setting.bool("fade", true));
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
        return shouldTrigger;
    }

    /** Returns the fade setting. */
    public boolean fade() {
        return fade.asBool();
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
