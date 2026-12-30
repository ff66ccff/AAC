package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Stores a short position history and exposes delayed combat positions. */
public final class BacktrackModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final int HISTORY_SIZE = 64;
    private static final long NANOS_PER_MILLI = 1_000_000L;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 100.0, 0.0, 500.0, 10.0)
            .visibleWhen(() -> mode.asMode() == MODE_STATIC));
    private final Setting min = add(Setting.number("min", 50.0, 0.0, 500.0, 10.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting max = add(Setting.number("max", 150.0, 0.0, 500.0, 10.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting vertical = add(Setting.bool("vertical", true));
    private final Setting interpolate = add(Setting.bool("interpolate", false));
    private final Setting pauseOnDamage = add(Setting.bool("pause_on_damage", false));
    private final Setting pauseTicks = add(Setting.number("pause_ticks", 4.0, 0.0, 20.0, 1.0)
            .visibleWhen(() -> this.pauseOnDamage.asBool()));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));

    private final Sample[] history = new Sample[HISTORY_SIZE];
    private int nextIndex;
    private int size;
    private int pausedTicksRemaining;
    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "backtrack";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /**
     * Records a position in the bounded history. The newest 64 samples are retained.
     *
     * @param nanoTime sample time in nanoseconds
     * @param x sample X coordinate
     * @param y sample Y coordinate
     * @param z sample Z coordinate
     */
    public void record(long nanoTime, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return;
        }
        history[nextIndex] = new Sample(nanoTime, x, y, z);
        nextIndex = (nextIndex + 1) % HISTORY_SIZE;
        if (size < HISTORY_SIZE) {
            size++;
        }
    }

    /**
     * Returns the position requested milliseconds in the past from the retained history.
     * STATIC uses {@code delay}; LEGIT chooses a random integer in the inclusive
     * {@code [min, max]} range. If history is empty, returns {@code null}. If there
     * are not enough old samples for the requested age, returns the most recent sample.
     *
     * @param nanoTime current time in nanoseconds
     * @return a copy containing {@code {x, y, z}}, or {@code null} for empty history
     */
    public double[] delayedPosition(long nanoTime) {
        if (size == 0) {
            return null;
        }
        Sample latest = sampleAt(size - 1);
        if (pausedTicksRemaining > 0) {
            return latest.position();
        }
        if (!rng.chance(chance.asNumber() / 100.0D)) {
            return latest.position();
        }

        long delayedMillis = mode.asMode() == MODE_STATIC ? delay.asInt() : randomDelayMillis();
        long targetTime = nanoTime - delayedMillis * NANOS_PER_MILLI;
        Sample oldest = sampleAt(0);
        if (targetTime < oldest.nanoTime) {
            return latest.position();
        }
        int selectedIndex = 0;
        for (int i = 1; i < size; i++) {
            Sample current = sampleAt(i);
            if (current.nanoTime > targetTime) {
                break;
            }
            selectedIndex = i;
        }
        double[] position;
        if (interpolate.asBool() && selectedIndex + 1 < size) {
            Sample from = sampleAt(selectedIndex);
            Sample to = sampleAt(selectedIndex + 1);
            long span = to.nanoTime - from.nanoTime;
            double fraction = span > 0L ? (double) (targetTime - from.nanoTime) / (double) span : 0.0;
            fraction = Math.max(0.0, Math.min(1.0, fraction));
            position = new double[] {
                    from.x + (to.x - from.x) * fraction,
                    from.y + (to.y - from.y) * fraction,
                    from.z + (to.z - from.z) * fraction
            };
        } else {
            position = sampleAt(selectedIndex).position();
        }
        if (!vertical.asBool()) {
            position[1] = latest.y;
        }
        return position;
    }

    @Override
    public void onDamage(GameApi game) {
        if (isEnabled() && pauseOnDamage.asBool()) {
            pausedTicksRemaining = pauseTicks.asInt();
        }
    }

    @Override
    public void onTick(GameApi game) {
        if (pausedTicksRemaining > 0) {
            pausedTicksRemaining--;
        }
    }

    /** Returns true when backtrack only applies while targeting an entity. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
    }

    /** Returns true when backtrack only applies while holding a weapon. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    @Override
    protected void onDisable() {
        clearHistory();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        clearHistory();
    }

    private long randomDelayMillis() {
        int low = Math.min(min.asInt(), max.asInt());
        int high = Math.max(min.asInt(), max.asInt());
        return rng.rangeInt(low, high);
    }

    private Sample sampleAt(int chronologicalIndex) {
        int oldestIndex = nextIndex - size;
        if (oldestIndex < 0) {
            oldestIndex += HISTORY_SIZE;
        }
        return history[(oldestIndex + chronologicalIndex) % HISTORY_SIZE];
    }

    private void clearHistory() {
        for (int i = 0; i < HISTORY_SIZE; i++) {
            history[i] = null;
        }
        nextIndex = 0;
        size = 0;
        pausedTicksRemaining = 0;
    }

    private static final class Sample {
        private final long nanoTime;
        private final double x;
        private final double y;
        private final double z;

        private Sample(long nanoTime, double x, double y, double z) {
            this.nanoTime = nanoTime;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        private double[] position() {
            return new double[] {x, y, z};
        }
    }
}
