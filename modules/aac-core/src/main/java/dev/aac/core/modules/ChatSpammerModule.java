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

    private final Random random = new Random();
    private boolean clockStarted;
    private long lastSpamNanos;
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
            return null;
        }
        if (!isReady(nanoTime) || messages.length == 0) {
            return null;
        }

        lastSpamNanos += intervalNanos();
        int index = nextLineIndex(messages.length);
        lastLineIndex = index;
        return messages[index];
    }

    /** Returns whether another message can be emitted at the supplied time. */
    public boolean isReady(long nanoTime) {
        if (!isEnabled() || !clockStarted) {
            return false;
        }
        long elapsed = nanoTime - lastSpamNanos;
        return elapsed >= intervalNanos();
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
        lastLineIndex = -1;
    }

    private long intervalNanos() {
        return Math.round(delay.asNumber() * NANOS_PER_SECOND);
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
