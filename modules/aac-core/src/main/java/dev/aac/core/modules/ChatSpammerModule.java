package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Random;

/** Sends configured chat lines on a deterministic cadence while enabled. */
public final class ChatSpammerModule extends AacModule {
    private static final int MODE_ORDER = 0;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final Setting mode = add(Setting.mode("mode", MODE_ORDER, "ORDER", "RANDOM"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.5, 10.0, 0.5));
    private final Setting lines = add(Setting.text("lines", "AAC"));
    private final Setting prefix = add(Setting.text("prefix", ""));
    private final Setting delayJitter = add(Setting.number("delay_jitter", 0.0, 0.0, 5.0, 0.5));
    private final Setting randomizeCase = add(Setting.bool("randomize_case", false));
    private final Setting onJoin = add(Setting.bool("on_join", false));
    private final Setting onDeath = add(Setting.bool("on_death", false));
    private final Setting startDelay = add(Setting.number("start_delay", 0.0, 0.0, 10.0, 0.5));

    private final Random random = new Random();
    private boolean clockStarted;
    private long lastSpamNanos;
    private long nextIntervalNanos = -1L;
    private int lastLineIndex = -1;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "chat_spammer";
    }

    /** Returns the next line when the configured delay has elapsed, or null otherwise. */
    public String nextMessage(long nanoTime) {
        if (!isEnabled()) {
            return null;
        }
        String[] messages = messageLines();
        if (!clockStarted) {
            clockStarted = true;
            lastSpamNanos = nanoTime;
            nextIntervalNanos = computeInterval(true);
            return null;
        }
        if (!isReady(nanoTime) || messages.length == 0) {
            return null;
        }

        lastSpamNanos += activeInterval();
        nextIntervalNanos = computeInterval(false);
        int index = nextLineIndex(messages.length);
        lastLineIndex = index;
        return formatMessage(messages[index]);
    }

    /** Returns whether another message can be emitted at the supplied time. */
    public boolean isReady(long nanoTime) {
        if (!isEnabled() || !clockStarted) {
            return false;
        }
        long elapsed = nanoTime - lastSpamNanos;
        return elapsed >= activeInterval();
    }

    /** Returns whether a message should be sent immediately when joining a world. */
    public boolean sendOnJoin() {
        return onJoin.asBool();
    }

    /** Returns whether a message should be sent on death. */
    public boolean sendOnDeath() {
        return onDeath.asBool();
    }

    @Override
    protected void onEnable() {
        resetState();
    }

    @Override
    protected void onDisable() {
        resetState();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetState();
    }

    private void resetState() {
        clockStarted = false;
        lastSpamNanos = 0L;
        nextIntervalNanos = -1L;
        lastLineIndex = -1;
    }

    private long intervalNanos() {
        return Math.round(delay.asNumber() * NANOS_PER_SECOND);
    }

    private long activeInterval() {
        return nextIntervalNanos >= 0L ? nextIntervalNanos : intervalNanos();
    }

    private long computeInterval(boolean first) {
        long base = intervalNanos();
        if (first) {
            base += Math.round(startDelay.asNumber() * NANOS_PER_SECOND);
        }
        if (delayJitter.asNumber() > 0.0) {
            base += (long) (random.nextDouble() * delayJitter.asNumber() * NANOS_PER_SECOND);
        }
        return base;
    }

    private String formatMessage(String message) {
        String result = message;
        if (randomizeCase.asBool()) {
            StringBuilder builder = new StringBuilder(result.length());
            for (int i = 0; i < result.length(); i++) {
                char c = result.charAt(i);
                builder.append(random.nextBoolean() ? Character.toUpperCase(c)
                        : Character.toLowerCase(c));
            }
            result = builder.toString();
        }
        String value = prefix.asText();
        return value.isEmpty() ? result : value + result;
    }

    private String[] messageLines() {
        String value = lines.asText();
        if (value.length() == 0) {
            return new String[0];
        }
        return value.split("\\r?\\n", -1);
    }

    private int nextLineIndex(int count) {
        if (count == 1) {
            return 0;
        }
        if (mode.asMode() == MODE_ORDER) {
            return (lastLineIndex + 1 + count) % count;
        }
        int index;
        do {
            index = random.nextInt(count);
        } while (index == lastLineIndex);
        return index;
    }
}
