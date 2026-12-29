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
 * and hesitation after pressing the key). {@code LINEAR} mode uses the bare base interval with
 * uniform jitter only.</p>
 */
public final class AutoClickerModule extends AacModule {
    private static final int HUMANIZE_HUMAN = 0;
    private static final int HUMANIZE_LINEAR = 1;
    private static final int MAX_CLICKS_PER_TICK = 3;
    private static final long MIN_DELAY_NANOS = ClickTiming.MIN_DELAY_NANOS;
    private static final long CPS_WINDOW_NANOS = 1_000_000_000L;
    private static final long HESITATION_MIN_NANOS = 60_000_000L;
    private static final long HESITATION_MAX_NANOS = 130_000_000L;
    private static final int HISTORY_SIZE = 64;

    private final Setting cps = add(Setting.number("cps", 12.0, 1.0, 30.0, 0.5));
    private final Setting jitter = add(Setting.number("jitter", 0.18, 0.0, 0.6, 0.01));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", true));
    private final Setting humanize = add(Setting.mode("humanize", HUMANIZE_HUMAN, "HUMAN", "LINEAR"));
    private final Setting burst = add(Setting.bool("burst", true)
            .visibleWhen(() -> this.humanize.asMode() == HUMANIZE_HUMAN));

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
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled() || !game.inWorld()) {
            return;
        }
        long now = nanoClock.getAsLong();
        boolean active = game.attackKeyDown() || !onlyWhileHolding.asBool();
        if (!active) {
            holding = false;
            lastClickNanos = now;
            nextIntervalNanos = drawHesitation();
            return;
        }
        if (!holding) {
            holding = true;
            lastClickNanos = now;
            nextIntervalNanos = drawHesitation();
        }
        int clicks = 0;
        while (now - lastClickNanos >= nextIntervalNanos && clicks < MAX_CLICKS_PER_TICK) {
            game.leftClick();
            clickCount++;
            recordClick(now);
            lastClickNanos += nextIntervalNanos;
            nextIntervalNanos = drawInterval();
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

    private long drawInterval() {
        double rate = cps.asNumber();
        double jit = jitter.asNumber();
        if (humanize.asMode() == HUMANIZE_LINEAR) {
            long base = (long) (1.0e9 / rate);
            long offset = Math.round(rng.range(-1.0, 1.0) * jit * base);
            return Math.max(MIN_DELAY_NANOS, base + offset);
        }
        if (burst.asBool()) {
            if (burstIndex >= burstDelays.length) {
                long base = (long) (1.0e9 / rate);
                burstDelays = ClickTiming.burst(rng, base, jit, rng.rangeInt(3, 6));
                burstIndex = 0;
            }
            return burstDelays[burstIndex++];
        }
        ClickTiming.CpsDistribution dist = new ClickTiming.CpsDistribution(rate, jit);
        return dist.nextIntervalNanos(rng);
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
