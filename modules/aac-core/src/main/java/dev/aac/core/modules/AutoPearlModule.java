package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Decides whether an ender pearl should be thrown at a nearby enemy. */
public final class AutoPearlModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 1, "LEGIT", "SMART"));
    private final Setting distance = add(Setting.number("distance", 8.0, 1.0, 32.0, 0.5));
    private final Setting maxDistance = add(Setting.number("max_distance", 0.0, 0.0, 64.0, 0.5));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting maxDelay = add(Setting.number("max_delay", 0.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileFalling = add(Setting.bool("only_while_falling", false));
    private final Setting onlyWhileSneaking = add(Setting.bool("only_while_sneaking", false));
    private final Setting autoSwitch = add(Setting.bool("auto_switch", false));
    private final Setting silentAim = add(Setting.bool("silent_aim", false));
    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastThrowTick = -1L;
    private int nextCooldownTicks = -1;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "auto_pearl";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
            rngPinned = true;
        }
    }

    /**
     * Returns whether a pearl may be thrown. A successful decision records the current tick
     * as the last throw tick, so callers should invoke this once per throw attempt.
     */
    public boolean shouldThrow(double nearestEnemyDistance, boolean onGround, boolean sneaking,
                               int pearls, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || pearls <= 0
                || !Double.isFinite(nearestEnemyDistance) || nearestEnemyDistance <= 0.0
                || nearestEnemyDistance < distance.asNumber()
                || (maxDistance.asNumber() > 0.0 && nearestEnemyDistance > maxDistance.asNumber())
                || (onlyWhileFalling.asBool() && onGround)
                || (onlyWhileSneaking.asBool() && !sneaking) || coolingDown(game)) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        markUsed(game);
        return true;
    }

    /** Records a successful pearl throw at the current game tick. */
    public void markUsed(GameApi game) {
        if (game != null) {
            lastThrowTick = game.tickCount();
            int low = delay.asInt();
            int high = maxDelay.asInt();
            if (high > low) {
                nextCooldownTicks = rng.rangeInt(low, high);
            } else {
                nextCooldownTicks = -1;
            }
        }
    }

    /** Returns whether the bridge should switch to a pearl slot automatically. */
    public boolean autoSwitch() {
        return autoSwitch.asBool();
    }

    /** Returns whether the bridge should aim silently without rotating the camera. */
    public boolean silentAim() {
        return silentAim.asBool();
    }

    private boolean coolingDown(GameApi game) {
        boolean randomCooldown = maxDelay.asInt() > delay.asInt() && nextCooldownTicks >= 0;
        int cooldown = randomCooldown ? nextCooldownTicks : delay.asInt();
        return lastThrowTick >= 0L && game.tickCount() - lastThrowTick < cooldown;
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        lastThrowTick = -1L;
        nextCooldownTicks = -1;
    }

    @Override
    protected void onDisable() {
        lastThrowTick = -1L;
        nextCooldownTicks = -1;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastThrowTick = -1L;
        nextCooldownTicks = -1;
    }
}
