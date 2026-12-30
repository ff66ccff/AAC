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
    private final Setting maxAttempts = add(Setting.number("max_attempts", 0.0, 0.0, 100.0, 1.0));
    private final Setting delayJitter = add(
            Setting.number("delay_jitter", 0.0, 0.0, 5000.0, 100.0));
    private final Setting onlyTimeout = add(Setting.bool("only_timeout", false));
    private final Setting notifyOnRetry = add(Setting.bool("notify", false));
    private final Setting playSound = add(Setting.bool("play_sound", false));
    private final Setting onJoinCommand = add(Setting.text("on_join_command", ""));
    private Rng rng = new Rng();
    private boolean hasAttempted;
    private long lastAttemptNanos;
    private int attempts;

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
        int limit = maxAttempts.asInt();
        if (limit > 0 && attempts >= limit) {
            return false;
        }
        long delayNanos = (long) (delay.asNumber() * 1_000_000.0);
        if (delayJitter.asNumber() > 0.0) {
            delayNanos += (long) (rng.nextDouble() * delayJitter.asNumber() * 1_000_000.0);
        }
        if (hasAttempted && nanoTime - lastAttemptNanos < delayNanos) {
            return false;
        }
        boolean firstAttempt = !hasAttempted;
        hasAttempted = true;
        lastAttemptNanos = nanoTime;
        attempts++;
        return firstAttempt || rng.chance(chance.asNumber() / 100.0);
    }

    /** Clears reconnect timing after a successful connection. */
    public void onReconnected() {
        hasAttempted = false;
        lastAttemptNanos = 0L;
        attempts = 0;
    }

    /** Returns the configured reconnect mode. */
    public String mode() {
        return mode.asModeName();
    }

    /** Returns whether only timeout disconnects should trigger reconnecting. */
    public boolean onlyTimeout() {
        return onlyTimeout.asBool();
    }

    /** Returns whether a status notification should be shown on reconnect attempts. */
    public boolean notifyOnRetry() {
        return notifyOnRetry.asBool();
    }

    /** Returns whether a sound should be played on reconnect attempts. */
    public boolean playSound() {
        return playSound.asBool();
    }

    /** Returns the command to run after a successful reconnect. */
    public String onJoinCommand() {
        return onJoinCommand.asText();
    }

    @Override
    protected void onDisable() {
        hasAttempted = false;
        lastAttemptNanos = 0L;
        attempts = 0;
    }
}
