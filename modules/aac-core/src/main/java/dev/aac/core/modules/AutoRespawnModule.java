package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when the game bridge may request a respawn from the death screen. */
public final class AutoRespawnModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "INSTANT"));
    private final Setting delay = add(Setting.number("delay", 1.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "auto_respawn";
    }

    /** Supplies a deterministic random source until the module is disabled or the world changes. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Both modes use the delay measured from the tick when the death screen opened. */
    public boolean shouldRespawn(boolean deathScreenOpen, long deathScreenTick, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !deathScreenOpen || deathScreenTick < 0L) {
            return false;
        }
        return game.tickCount() - deathScreenTick >= delay.asInt()
                && rng.chance(chance.asNumber() / 100.0);
    }

    @Override
    protected void onDisable() {
        rng = new Rng();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng();
    }
}
