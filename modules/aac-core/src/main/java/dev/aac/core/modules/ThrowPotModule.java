package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when a healing potion should be thrown. */
public final class ThrowPotModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 1, "PREDICT", "SMART"));
    private final Setting health = add(Setting.number("health", 14.0, 1.0, 20.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastUseTick = -1L;

    @Override
    public Category category() { return Category.INVENTORY; }

    @Override
    public String id() { return "throw_pot"; }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
            rngPinned = true;
        }
    }

    /** Returns whether a potion can be thrown under the current settings. */
    public boolean shouldThrow(float playerHealth, int slotHealingPotions, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || playerHealth <= 0.0f
                || playerHealth > health.asNumber() || slotHealingPotions <= 0
                || coolingDown(game)) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        markUsed(game);
        return true;
    }

    /** Records a potion use at the current game tick. */
    public void markUsed(GameApi game) {
        if (game != null) {
            lastUseTick = game.tickCount();
        }
    }

    private boolean coolingDown(GameApi game) {
        return lastUseTick >= 0L && game.tickCount() - lastUseTick < delay.asInt();
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        lastUseTick = -1L;
    }

    @Override
    protected void onDisable() { lastUseTick = -1L; }

    @Override
    public void onWorldLeave(GameApi game) { lastUseTick = -1L; }
}
