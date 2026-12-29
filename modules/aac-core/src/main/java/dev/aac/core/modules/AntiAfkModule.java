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
    private final Setting jump = add(Setting.bool("jump", true));
    private final Setting swing = add(Setting.bool("swing", true));
    private final Setting rotate = add(Setting.number("rotate", 15.0, 0.0, 45.0, 5.0));

    private Rng rng = new Rng();
    private long lastActionNanos;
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
            hasActionTime = true;
            return false;
        }
        long intervalNanos = (long) (interval.asNumber() * 1_000_000_000L);
        if (nanoTime - lastActionNanos < intervalNanos) {
            return false;
        }
        lastActionNanos = nanoTime;
        return true;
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
