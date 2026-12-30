package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a timed anti-AFK action decision and optional yaw adjustment. */
public final class AntiAfkModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting interval = add(Setting.number("interval", 20.0, 5.0, 60.0, 1.0));
    private final Setting maxInterval = add(Setting.number("max_interval", 20.0, 5.0, 120.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting jump = add(Setting.bool("jump", true));
    private final Setting swing = add(Setting.bool("swing", true));
    private final Setting rotate = add(Setting.number("rotate", 15.0, 0.0, 45.0, 5.0));
    private final Setting pitchRange = add(Setting.number("pitch_range", 5.0, 0.0, 30.0, 1.0));
    private final Setting swapSlot = add(Setting.bool("swap_slot", false));
    private final Setting move = add(Setting.bool("move", false));

    private Rng rng = new Rng();
    private long lastActionNanos;
    private long nextIntervalNanos;
    private boolean hasActionTime;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "anti_afk";
    }

    /** Pins a deterministic random source for tests and callers that need stable output. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether an anti-AFK action should run at the supplied monotonic time. */
    public boolean shouldAct(long nanoTime, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!hasActionTime) {
            lastActionNanos = nanoTime;
            nextIntervalNanos = sampleIntervalNanos();
            hasActionTime = true;
            return false;
        }
        if (nanoTime - lastActionNanos < nextIntervalNanos) {
            return false;
        }
        if (chance.asNumber() < 100.0 && !rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastActionNanos = nanoTime;
        nextIntervalNanos = sampleIntervalNanos();
        return true;
    }

    private long sampleIntervalNanos() {
        double seconds = interval.asNumber();
        if (maxInterval.asNumber() > seconds) {
            seconds = rng.range(seconds, maxInterval.asNumber());
        }
        return Math.max(0L, (long) (seconds * 1_000_000_000L));
    }

    /** Returns a normalized yaw using the selected rotation mode. */
    public float nextYaw(float currentYaw, Rng source) {
        Rng actual = source == null ? rng : source;
        double result = currentYaw;
        if (mode.asMode() == MODE_LEGIT) {
            result += actual.range(-rotate.asNumber(), rotate.asNumber());
        } else {
            result += rotate.asNumber();
        }
        return normalizeYaw((float) result);
    }

    /** Returns a normalized yaw using the module random source. */
    public float nextYaw(float currentYaw) {
        return nextYaw(currentYaw, rng);
    }

    /** Returns a pitch adjustment using the selected rotation mode, clamped to valid pitch. */
    public float nextPitch(float currentPitch) {
        double result = currentPitch;
        if (mode.asMode() == MODE_LEGIT) {
            result += rng.range(-pitchRange.asNumber(), pitchRange.asNumber());
        } else {
            result += pitchRange.asNumber();
        }
        if (result < -90.0f) {
            result = -90.0f;
        } else if (result > 90.0f) {
            result = 90.0f;
        }
        return (float) result;
    }

    /** Applies the configured anti-AFK actions through the game bridge. */
    public boolean performAction(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        boolean acted = false;
        if (jump.asBool()) {
            game.jump();
            acted = true;
        }
        if (swing.asBool()) {
            game.swing();
            acted = true;
        }
        if (rotate.asNumber() > 0.0) {
            game.setYaw(nextYaw(game.yaw()));
            game.setPitch(nextPitch(game.pitch()));
            acted = true;
        }
        if (swapSlot.asBool()) {
            game.setSelectedSlot((game.selectedSlot() + 1) % 9);
            acted = true;
        }
        return acted;
    }

    /** Returns whether the bridge should simulate movement input while AFK. */
    public boolean moveEnabled() {
        return move.asBool();
    }

    @Override
    protected void onDisable() {
        resetActionTime();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetActionTime();
    }

    private void resetActionTime() {
        lastActionNanos = 0L;
        nextIntervalNanos = 0L;
        hasActionTime = false;
    }

    private static float normalizeYaw(float yaw) {
        float result = yaw % 360.0f;
        if (result <= -180.0f) {
            result += 360.0f;
        } else if (result > 180.0f) {
            result -= 360.0f;
        }
        return result;
    }
}
