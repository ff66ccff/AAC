package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides when the game bridge may reconnect after a disconnect. */
public final class AutoReconnectModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "FAST"));
    private final Setting delay = add(Setting.number("delay", 2000.0, 500.0, 10000.0, 500.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyKicked = add(Setting.bool("only_kicked", true));
    private Rng rng = new Rng();
    private boolean hasAttempted;
    private long lastAttemptNanos;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "auto_reconnect";
    }

    /** Supplies a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /**
     * Returns whether to attempt a reconnect. The first eligible disconnect is considered
     * immediately; later attempts require the configured delay. Each eligible attempt updates
     * its timestamp, including attempts rejected by the chance setting.
     *
     * @param disconnected whether the client is disconnected
     * @param kicked whether the disconnect was caused by a kick
     * @param nanoTime current monotonic time in nanoseconds
     * @return true when a reconnect attempt should be made
     */
    public boolean shouldReconnect(boolean disconnected, boolean kicked, long nanoTime) {
        if (!isEnabled() || !disconnected || (onlyKicked.asBool() && !kicked)) {
            return false;
        }
        long delayNanos = (long) (delay.asNumber() * 1_000_000.0);
        if (hasAttempted && nanoTime - lastAttemptNanos < delayNanos) {
            return false;
        }
        boolean firstAttempt = !hasAttempted;
        hasAttempted = true;
        lastAttemptNanos = nanoTime;
        return firstAttempt || rng.chance(chance.asNumber() / 100.0);
    }

    /** Clears reconnect timing after a successful connection. */
    public void onReconnected() {
        hasAttempted = false;
        lastAttemptNanos = 0L;
    }
}
