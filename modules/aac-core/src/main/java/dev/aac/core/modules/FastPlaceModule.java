package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a configurable placement timing decision for the game bridge. */
public final class FastPlaceModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final long NO_USE_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting blocksOnly = add(Setting.bool("blocks_only", true));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", false));
    private final Setting itemFilter = add(Setting.text("item_filter", ""));
    private final Setting minHoldTime = add(
            Setting.number("min_hold_time", 0.0, 0.0, 1000.0, 50.0));
    private final Setting applyTo = add(
            Setting.mode("apply_to", 2, "BLOCKS", "PROJECTILES", "BOTH"));
    private final Setting pitchCheck = add(Setting.bool("pitch_check", false));
    private final Setting startDelay = add(Setting.number("start_delay", 0.0, 0.0, 1000.0, 50.0));

    private Rng rng = new Rng();
    private long lastUseTick = NO_USE_TICK;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "fast_place";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Records the tick when the player uses an item. */
    public void onUse(GameApi game) {
        if (isEnabled() && game != null) {
            lastUseTick = game.tickCount();
        }
    }

    /** Returns whether the bridge may place at the current tick. */
    public boolean canPlace(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (mode.asMode() == MODE_STATIC) {
            return rng.chance(chance.asNumber() / 100.0);
        }
        return ticksSinceUse(game) >= delay.asInt()
                && rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns the number of ticks since the last recorded use. */
    public long ticksSinceUse(GameApi game) {
        if (lastUseTick == NO_USE_TICK || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastUseTick;
    }

    /** Returns whether only block items may be placed quickly. */
    public boolean blocksOnly() {
        return blocksOnly.asBool();
    }

    /** Returns whether activation requires the use key to be held. */
    public boolean onlyWhileHolding() {
        return onlyWhileHolding.asBool();
    }

    /** Returns the configured comma-separated item filter. */
    public String itemFilter() {
        return itemFilter.asText();
    }

    /** Returns how long the use key must be held in milliseconds before activating. */
    public double minHoldTime() {
        return minHoldTime.asNumber();
    }

    /** Returns which item categories the module applies to. */
    public String applyTo() {
        return applyTo.asModeName();
    }

    /** Returns whether placement should require looking downward. */
    public boolean pitchCheck() {
        return pitchCheck.asBool();
    }

    /** Returns the start delay in milliseconds before fast placement activates. */
    public double startDelayValue() {
        return startDelay.asNumber();
    }

    @Override
    protected void onDisable() {
        lastUseTick = NO_USE_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastUseTick = NO_USE_TICK;
    }
}
