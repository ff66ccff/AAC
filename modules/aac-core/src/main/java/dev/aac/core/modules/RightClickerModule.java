package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.function.LongSupplier;

/** Simulates right clicks at a configurable rate while the module is active. */
public final class RightClickerModule extends AacModule {
    private static final long NANOS_PER_SECOND = 1000000000L;
    private static final int MAX_CLICKS_PER_TICK = 2;

    private final Setting cps = add(Setting.number("cps", 10.0, 1.0, 20.0, 0.5));
    private final Setting jitter = add(Setting.number("jitter", 20.0, 0.0, 50.0, 1.0));
    private final Setting onlyWhileUse = add(Setting.bool("only_while_use", true));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delayTicks = add(Setting.number("delay_ticks", 0.0, 0.0, 5.0, 1.0));
    private final Setting pauseOnAttack = add(Setting.bool("pause_on_attack", false));
    private final Setting blocksOnly = add(Setting.bool("blocks_only", false));
    private final Setting inventoryCps = add(Setting.number("inventory_cps", 10.0, 1.0, 20.0, 0.5));

    private LongSupplier nanoClock = System::nanoTime;
    private Rng rng = new Rng();
    private long lastRight;
    private long nextInterval;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "right_clicker";
    }

    /** Replaces the time source; tests can supply a deterministic virtual clock. */
    public void setNanoClock(LongSupplier clock) {
        if (clock != null) {
            nanoClock = clock;
        }
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled()) {
            return;
        }
        if (game == null || !game.inWorld()
                || (onlyWhileUse.asBool() && !game.useKeyDown())
                || (pauseOnAttack.asBool() && game.attackKeyDown())
                || (blocksOnly.asBool() && !game.holdingBlock())) {
            resetTiming();
            return;
        }

        long now = nanoClock.getAsLong();
        double rate = game.containerOpen() ? inventoryCps.asNumber() : cps.asNumber();
        if (lastRight == 0L) {
            lastRight = now;
            nextInterval = drawInterval(rate);
            return;
        }

        int clicks = 0;
        while (now - lastRight >= nextInterval && clicks < MAX_CLICKS_PER_TICK) {
            if (rng.chance(chance.asNumber() / 100.0)) {
                game.rightClick();
            }
            lastRight += nextInterval;
            nextInterval = drawInterval(rate);
            clicks++;
        }
    }

    private long drawInterval(double rate) {
        double base = (double) NANOS_PER_SECOND / rate;
        double fraction = jitter.asNumber() / 100.0;
        return Math.max(1L, (long) (base * rng.range(1.0 - fraction, 1.0 + fraction)));
    }

    /** Returns true when right clicks should be restricted to usable blocks. */
    public boolean isBlocksOnly() {
        return blocksOnly.asBool();
    }

    /** Returns the CPS the bridge should use while a container screen is open. */
    public double inventoryCps() {
        return inventoryCps.asNumber();
    }

    @Override
    protected void onEnable() {
        resetTiming();
    }

    @Override
    protected void onDisable() {
        resetTiming();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetTiming();
    }

    private void resetTiming() {
        lastRight = 0L;
        nextInterval = 0L;
    }
}
