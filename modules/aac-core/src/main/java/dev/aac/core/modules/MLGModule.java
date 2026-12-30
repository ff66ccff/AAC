package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Determines when an MLG water-bucket action may be attempted. */
public final class MLGModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting minFall = add(Setting.number("min_fall", 2.0, 0.5, 10.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting pickupWater = add(Setting.bool("pickup_water", false));
    private final Setting autoSwitch = add(Setting.bool("auto_switch", false));
    private final Setting silentAim = add(Setting.bool("silent_aim", false));
    private final Setting aimPitch = add(Setting.number("aim_pitch", 90.0, 60.0, 90.0, 1.0));
    private final Setting restoreRotation = add(Setting.bool("restore_rotation", true));

    private Rng rng = new Rng();
    private long lastMlgTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "mlg";
    }

    /** Returns true when the current fall qualifies and passes cooldown and chance checks. */
    public boolean shouldMLG(boolean onGround, double fallDistance, boolean hasWaterBucket,
                             GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || onGround
                || !Double.isFinite(fallDistance) || fallDistance < minFall.asNumber()
                || !hasWaterBucket) {
            return false;
        }

        long tick = game.tickCount();
        if (lastMlgTick != Long.MIN_VALUE && tick - lastMlgTick < delay.asInt()) {
            return false;
        }

        double percent = chance.asNumber();
        if (percent <= 0.0 || (percent < 100.0 && rng.nextDouble() * 100.0 >= percent)) {
            return false;
        }
        lastMlgTick = tick;
        return true;
    }

    /** Returns whether the bridge should pick the placed water back up. */
    public boolean pickupWater() {
        return pickupWater.asBool();
    }

    /** Returns whether the bridge should switch to a water bucket slot automatically. */
    public boolean autoSwitch() {
        return autoSwitch.asBool();
    }

    /** Returns whether rotation corrections should be sent silently. */
    public boolean silentAim() {
        return silentAim.asBool();
    }

    /** Returns the target pitch used for the water placement. */
    public float aimPitch() {
        return (float) aimPitch.asNumber();
    }

    /** Returns true when the STATIC mode is selected. */
    public boolean staticMode() {
        return "STATIC".equals(mode.asModeName());
    }

    /**
     * Returns the pitch for the next water placement. In LEGIT silent-aim mode this samples
     * RavenXD's dedicated 81-84 degree band; other LEGIT placements add a small random
     * offset around aim_pitch; STATIC uses the configured pitch exactly.
     */
    public float nextAimPitch() {
        return nextAimPitch(true);
    }

    /**
     * Returns the next placement pitch. For LEGIT silent aim, not moving straight forward
     * uses RavenXD's 90 degree branch; otherwise it samples 81-84 degrees.
     */
    public float nextAimPitch(boolean straightForward) {
        double configured = aimPitch.asNumber();
        if (staticMode()) return (float) configured;
        if (silentAim.asBool()) {
            return straightForward ? (float) rng.range(81.0, 84.0) : 90.0f;
        }
        double low = Math.max(60.0, configured - 3.0);
        double high = Math.min(90.0, configured + 3.0);
        return (float) rng.range(low, high);
    }

    /** Returns whether the bridge should restore the camera rotation after saving the fall. */
    public boolean restoreRotation() {
        return restoreRotation.asBool();
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source == null) {
            throw new IllegalArgumentException("Rng must not be null");
        }
        rng = source;
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private void resetCooldown() {
        lastMlgTick = Long.MIN_VALUE;
    }
}
