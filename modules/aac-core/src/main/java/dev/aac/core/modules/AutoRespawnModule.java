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
    private final Setting onlyWhenDead = add(Setting.bool("only_when_dead", true));
    private final Setting autoRejoin = add(Setting.bool("auto_rejoin", false));
    private final Setting rejoinDelay = add(Setting.number("rejoin_delay", 0.0, 0.0, 500.0, 10.0));
    private final Setting oneShot = add(Setting.bool("one_shot", false));
    private final Setting notify = add(Setting.bool("notify", false));
    private final Setting closeScreen = add(Setting.bool("close_screen", true));
    private Rng rng = new Rng();
    private boolean respawned;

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
        if (!isEnabled() || game == null || !game.inWorld() || !deathScreenOpen
                || deathScreenTick < 0L) {
            return false;
        }
        if (oneShot.asBool() && respawned) {
            return false;
        }
        if (game.tickCount() - deathScreenTick < delay.asInt()
                || !rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        respawned = true;
        if (notify.asBool()) {
            game.notify("Respawned");
        }
        return true;
    }

    /** Returns the mode suffix used by the bridge when equipping/activating. */
    public String mode() {
        return mode.asModeName();
    }

    /** Returns whether respawning is limited to an open death screen. */
    public boolean onlyWhenDead() {
        return onlyWhenDead.asBool();
    }

    /** Returns whether the bridge should automatically rejoin the server after respawn. */
    public boolean autoRejoin() {
        return autoRejoin.asBool();
    }

    /** Returns the delay in milliseconds before rejoining. */
    public double rejoinDelay() {
        return rejoinDelay.asNumber();
    }

    /** Returns whether the close-screen action should be performed. */
    public boolean closeScreen() {
        return closeScreen.asBool();
    }

    @Override
    protected void onDisable() {
        rng = new Rng();
        respawned = false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng();
        respawned = false;
    }
}
