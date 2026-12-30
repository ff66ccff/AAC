package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls the tick delay used by the game bridge when mining blocks. */
public final class FastBreakModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final long NO_MINE_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 4.0, 1.0)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileMining = add(Setting.bool("only_while_mining", false));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", false));
    private final Setting toolFilter = add(Setting.text("tool_filter", ""));
    private final Setting blockFilter = add(Setting.text("block_filter", ""));
    private final Setting breakDamage = add(
            Setting.number("break_damage", 0.8, 0.1, 1.0, 0.05));
    private final Setting startDelay = add(Setting.number("start_delay", 0.0, 0.0, 20.0, 1.0));

    private Rng rng = new Rng();
    private long lastMineTick = NO_MINE_TICK;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "fastbreak";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Records the current tick when the enabled module mines a block. */
    public void onMine(GameApi game) {
        if (isEnabled() && game != null) {
            lastMineTick = game.tickCount();
        }
    }

    /** Returns whether the bridge may mine a block at the current tick. */
    public boolean canMine(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return true;
        }
        if (mode.asMode() == MODE_STATIC) {
            return rng.chance(chance.asNumber() / 100.0);
        }
        return ticksSinceMine(game) >= delay.asInt()
                && rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns the number of ticks since the last recorded mine action. */
    public long ticksSinceMine(GameApi game) {
        if (lastMineTick == NO_MINE_TICK || game == null) {
            return Long.MAX_VALUE;
        }
        return game.tickCount() - lastMineTick;
    }

    /** Returns whether activation requires the player to be mining. */
    public boolean onlyWhileMining() {
        return onlyWhileMining.asBool();
    }

    /** Returns whether activation requires a tool to be held. */
    public boolean onlyWhileHolding() {
        return onlyWhileHolding.asBool();
    }

    /** Returns the configured comma-separated tool filter. */
    public String toolFilter() {
        return toolFilter.asText();
    }

    /** Returns the configured comma-separated block filter. */
    public String blockFilter() {
        return blockFilter.asText();
    }

    /** Returns the break progress target between 0.1 and 1.0. */
    public double breakDamage() {
        return breakDamage.asNumber();
    }

    /** Returns the ticks to wait before fast breaking activates. */
    public int startDelayTicks() {
        return startDelay.asInt();
    }

    @Override
    protected void onDisable() {
        lastMineTick = NO_MINE_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastMineTick = NO_MINE_TICK;
    }
}
