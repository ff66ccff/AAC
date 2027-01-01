package dev.aac.core.state;

import dev.aac.core.AacLog;
import dev.aac.core.game.GameApi;
import dev.aac.core.i18n.I18n;
import java.util.Arrays;

/** One streak per callback: a working tick must not mask a repeatedly failing HUD or event. */
final class ModuleHealth {
    enum Phase { TICK, ATTACK, DAMAGE, WORLD_JOIN, WORLD_LEAVE, HUD_MODEL, HUD_DRAW, HUD_ENTRY, BRIDGE }

    private static final int LIMIT = 3;
    private final int[] streak = new int[Phase.values().length];
    private int failures;
    private boolean tripped;

    int failures() { return failures; }
    boolean tripped() { return tripped; }

    void reset() {
        Arrays.fill(streak, 0);
        tripped = false;
    }

    void success(Phase phase) {
        streak[phase.ordinal()] = 0;
    }

    void lifecycleFailure(AacModule module, String action) {
        failures++;
        AacLog.warn("Module " + module.id() + " failed to " + action);
    }

    void failure(AacModule module, GameApi game, Phase phase) {
        failures++;
        if (++streak[phase.ordinal()] < LIMIT || !module.isEnabled() || tripped) return;
        tripped = true;
        module.setEnabled(false);
        AacLog.warn("Disabled " + module.id() + " after " + LIMIT + " consecutive failures in " + phase);
        if (game == null) return;
        try {
            String message = I18n.get().tr("notification.module_disabled").replace("{module}", module.id());
            game.notify(message + " (" + phase + " x" + LIMIT + ")");
        } catch (RuntimeException | LinkageError | AssertionError ignored) {
            // The display channel itself can be unavailable during a world transition.
        }
    }
}
