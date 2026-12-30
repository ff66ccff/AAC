package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.ClickTiming;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.function.LongSupplier;

/**
 * Clicks the left mouse button at a human-like clicks-per-second rate while the attack key is
 * held. Timing is driven by a nanosecond accumulator advanced in {@link #onTick(GameApi)}; no
 * threads or sleeps are used and at most three clicks are emitted per tick.
 *
 * <p>{@code HUMAN} mode draws intervals from {@link ClickTiming} (optional micro-pause bursts
 * and hesitation after pressing the key). Both modes apply the selected bounded jitter model.</p>
 */
public final class AutoClickerModule extends AacModule {
    private static final int HUMANIZE_HUMAN = 0;
    private static final int HUMANIZE_LINEAR = 1;
    private static final int JITTER_UNIFORM = 0;
    private static final int JITTER_GAUSSIAN = 1;
    private static final int MAX_CLICKS_PER_TICK = 3;
    private static final long MIN_DELAY_NANOS = ClickTiming.MIN_DELAY_NANOS;
    private static final long CPS_WINDOW_NANOS = 1_000_000_000L;
    private static final long HESITATION_MIN_NANOS = 60_000_000L;
    private static final long HESITATION_MAX_NANOS = 130_000_000L;
    private static final int HISTORY_SIZE = 64;

    private final Setting cps = add(Setting.number("cps", 12.0, 1.0, 30.0, 0.5));
    private final Setting jitter = add(Setting.number("jitter", 10.0, 0.0, 50.0, 1.0));
    private final Setting jitterMode = add(Setting.mode("jitter_mode", JITTER_UNIFORM,
            "UNIFORM", "GAUSSIAN"));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", true));
    private final Setting humanize = add(Setting.mode("humanize", HUMANIZE_HUMAN, "HUMAN", "LINEAR"));
    private final Setting burst = add(Setting.bool("burst", true)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN));
    private final Setting burstMin = add(Setting.number("burst_min", 3.0, 1.0, 10.0, 1.0)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN && this.burst.asBool()));
    private final Setting burstMax = add(Setting.number("burst_max", 6.0, 1.0, 10.0, 1.0)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN && this.burst.asBool()));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting blockHit = add(Setting.number("block_hit", 0.0, 0.0, 100.0, 5.0));
    private final Setting clickOnDamage = add(Setting.bool("click_on_damage", false));
    private final Setting breakBlocks = add(Setting.bool("break_blocks", true));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));

    private LongSupplier nanoClock = System::nanoTime;
    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastClickNanos;
    private long nextIntervalNanos;
    private boolean holding;
    private long clickCount;
    private long[] burstDelays = new long[0];
    private int burstIndex;
    private final long[] recentClicks = new long[HISTORY_SIZE];
    private int recentIndex;
    private int recentFilled;
    private boolean slowPhase;
    private double slowFactor = 1.0;
    private long phaseEndNanos;
    private long extraEndNanos;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "auto_clicker";
    }

    /** Replaces the time source (tests use a deterministic fake clock). */
    public void setNanoClock(LongSupplier clock) {
        if (clock != null) {
            this.nanoClock = clock;
        }
    }

    /** Pins a deterministic random source; survives enable/disable cycles for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
            this.rngPinned = true;
        }
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        resetState();
        clickCount = 0L;
        recentIndex = 0;
        recentFilled = 0;
        slowPhase = false;
        slowFactor = 1.0;
        phaseEndNanos = 0L;
        extraEndNanos = 0L;
    }

    @Override
    protected void onDisable() {
        resetState();
    }

    private void resetState() {
        holding = false;
        lastClickNanos = 0L;
        nextIntervalNanos = 0L;
        burstDelays = new long[0];
        burstIndex = 0;
        recentIndex = 0;
        recentFilled = 0;
    }

    /** Returns true when the module keeps clicking while mining blocks. */
    public boolean clicksWhileBreaking() {
        return breakBlocks.asBool();
    }

    /** Returns true when clicks should be restricted to weapon items. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    @Override
    public void onDamage(GameApi game) {
        if (!isEnabled() || !clickOnDamage.asBool() || game == null || !game.inWorld()) {
            return;
        }
        long now = nanoClock.getAsLong();
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return;
        }
        game.leftClick();
        clickCount++;
        recordClick(now);
        lastClickNanos = now;
        nextIntervalNanos = drawHesitation();
        if (blockHit.asNumber() > 0.0 && rng.chance(blockHit.asNumber() / 100.0)) {
            game.rightClick();
        }
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled()) {
            return;
        }
        if (!game.inWorld()) {
            resetState();
            return;
        }
        long now = nanoClock.getAsLong();
        boolean active = game.attackKeyDown() || !onlyWhileHolding.asBool();
        if (weaponOnly.asBool() && !game.holdingWeapon()) active = false;
        if (!breakBlocks.asBool() && game.breakingBlock()) active = false;
        if (!active) {
            if (holding) {
                holding = false;
                lastClickNanos = now;
                nextIntervalNanos = drawHesitation();
            }
            return;
        }
        if (!holding) {
            holding = true;
            lastClickNanos = now;
            nextIntervalNanos = drawHesitation();
        }
        int clicks = 0;
        while (now - lastClickNanos >= nextIntervalNanos && clicks < MAX_CLICKS_PER_TICK) {
            if (rng.chance(chance.asNumber() / 100.0)) {
                game.leftClick();
                clickCount++;
                recordClick(now);
                if (blockHit.asNumber() > 0.0 && rng.chance(blockHit.asNumber() / 100.0)) {
                    game.rightClick();
                }
            }
            lastClickNanos += nextIntervalNanos;
            nextIntervalNanos = drawInterval(now);
            clicks++;
        }
        if (clicks >= MAX_CLICKS_PER_TICK && now - lastClickNanos >= nextIntervalNanos) {
            lastClickNanos = now;
        }
    }

    private long drawHesitation() {
        return rng.rangeInt((int) (HESITATION_MIN_NANOS / 1_000_000L),
                (int) (HESITATION_MAX_NANOS / 1_000_000L)) * 1_000_000L;
    }

    private long drawInterval(long now) {
        double rate = cps.asNumber();
        double jit = jitter.asNumber() / 100.0;
        long base = Math.max(MIN_DELAY_NANOS, (long) (1.0e9 / rate));
        if (humanize.asMode() == HUMANIZE_LINEAR) {
            return applyJitter(base, base, jit);
        }
        long interval;
        if (burst.asBool()) {
            if (burstIndex >= burstDelays.length) {
                int low = Math.min(burstMin.asInt(), burstMax.asInt());
                int high = Math.max(burstMin.asInt(), burstMax.asInt());
                burstDelays = ClickTiming.burst(rng, base, 0.0, rng.rangeInt(low, high));
                burstIndex = 0;
            }
            interval = applyJitter(burstDelays[burstIndex++], base, jit);
            interval = applySlowPhase(interval, now);
        } else {
            ClickTiming.CpsDistribution distribution = new ClickTiming.CpsDistribution(rate, 0.0);
            long humanDelay = distribution.nextIntervalNanos(rng);
            interval = applyJitter(humanDelay, base, jit);
        }
        return Math.max(MIN_DELAY_NANOS, interval);
    }

    /** RavenXD-style multi-second slow phase and occasional extra 50-90 ms pause. */
    private long applySlowPhase(long interval, long now) {
        if (phaseEndNanos == 0L || now > phaseEndNanos) {
            if (slowPhase) {
                slowPhase = false;
            } else if (rng.rangeInt(0, 99) >= 20) {
                slowPhase = true;
                slowFactor = rng.range(1.1, 1.25);
            }
            phaseEndNanos = now + rng.rangeInt(700, 2200) * 1_000_000L;
        }
        double adjusted = interval;
        if (slowPhase) adjusted *= slowFactor;
        if (extraEndNanos == 0L || now > extraEndNanos) {
            if (rng.rangeInt(0, 99) >= 25) {
                adjusted += rng.rangeInt(50, 90) * 1_000_000L;
            }
            extraEndNanos = now + rng.rangeInt(700, 2200) * 1_000_000L;
        }
        return Math.max(MIN_DELAY_NANOS, Math.round(adjusted));
    }

    private long applyJitter(long interval, long base, double fraction) {
        if (fraction <= 0.0) {
            return Math.max(MIN_DELAY_NANOS, interval);
        }
        double offset;
        if (jitterMode.asMode() == JITTER_GAUSSIAN) {
            offset = rng.truncatedGaussian(0.0, fraction / 3.0, -fraction, fraction);
        } else {
            offset = rng.range(-fraction, fraction);
        }
        long adjusted = interval + Math.round(base * offset);
        return Math.max(MIN_DELAY_NANOS, adjusted);
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetState();
    }

    private void recordClick(long now) {
        recentClicks[recentIndex] = now;
        recentIndex = (recentIndex + 1) % HISTORY_SIZE;
        if (recentFilled < HISTORY_SIZE) {
            recentFilled++;
        }
    }

    /** Returns the number of clicks emitted since the module was last enabled. */
    public long clickCount() {
        return clickCount;
    }

    /** Returns an estimate of clicks per second over the trailing one second window. */
    public double lastCps() {
        long now = nanoClock.getAsLong();
        int count = 0;
        for (int i = 0; i < recentFilled; i++) {
            long delta = now - recentClicks[i];
            if (delta >= 0L && delta <= CPS_WINDOW_NANOS) {
                count++;
            }
        }
        return count;
    }
}
