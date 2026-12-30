package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Makes a deterministic, configurable fake-lag decision for the game bridge. */
public final class FakeLagModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 1, "STATIC", "DYNAMIC"));
    private final Setting delay = add(Setting.number("delay", 300.0, 50.0, 1000.0, 50.0)
            .visibleWhen(() -> mode.asMode() == 0));
    private final Setting min = add(Setting.number("min", 200.0, 50.0, 1000.0, 50.0)
            .visibleWhen(() -> mode.asMode() == 1));
    private final Setting max = add(Setting.number("max", 600.0, 50.0, 1000.0, 50.0)
            .visibleWhen(() -> mode.asMode() == 1));
    private final Setting onlyWhileCombat = add(Setting.bool("only_while_combat", false));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting flushOnAttack = add(Setting.bool("flush_on_attack", false));
    private final Setting flushOnDamage = add(Setting.bool("flush_on_damage", false));
    private final Setting pulse = add(Setting.number("pulse", 0.0, 0.0, 1000.0, 50.0));
    private final Setting maxPackets = add(Setting.number("max_packets", 0.0, 0.0, 500.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "fake_lag";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the lag duration in milliseconds for the active mode. */
    public long lagMillis() {
        if (mode.asMode() == 0) {
            return delay.asInt();
        }
        int low = Math.min(min.asInt(), max.asInt());
        int high = Math.max(min.asInt(), max.asInt());
        return rng.rangeInt(low, high);
    }

    /** Returns whether fake lag should be applied for the current context. */
    public boolean shouldLag(boolean inCombat, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (onlyWhileCombat.asBool() && !inCombat) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.backKeyDown()) {
            return false;
        }
        if (flushOnAttack.asBool() && game.attackKeyDown()) {
            return false;
        }
        if (flushOnDamage.asBool() && game.playerHurtTime() > 0) {
            return false;
        }
        return rng.chance(chance.asNumber() / 100.0D);
    }

    /** Returns the pulse interval in milliseconds, or 0 when pulsing is disabled. */
    public int pulseMillis() {
        return pulse.asInt();
    }

    /** Returns the packet cap, or 0 when no cap is configured. */
    public int maxPackets() {
        return maxPackets.asInt();
    }
}
