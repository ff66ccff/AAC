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
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileFalling = add(Setting.bool("only_while_falling", false));
    private Rng rng = new Rng();
    private boolean rngPinned;
    private long lastThrowTick = -1L;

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
                || nearestEnemyDistance <= 0.0 || nearestEnemyDistance < distance.asNumber()
                || (onlyWhileFalling.asBool() && onGround) || coolingDown(game)) {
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
        }
    }

    private boolean coolingDown(GameApi game) {
        return lastThrowTick >= 0L && game.tickCount() - lastThrowTick < delay.asInt();
    }

    @Override
    protected void onEnable() {
        if (!rngPinned) {
            rng = new Rng(System.nanoTime());
        }
        lastThrowTick = -1L;
    }

    @Override
    protected void onDisable() {
        lastThrowTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastThrowTick = -1L;
    }
}
