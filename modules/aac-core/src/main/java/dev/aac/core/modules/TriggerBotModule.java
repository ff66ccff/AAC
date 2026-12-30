package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * Provides a pure decision for attacking the target currently under the crosshair.
 * The {@code SINGLE} and {@code MULTI} settings share the same checks here because the
 * bridge supplies only one target snapshot at a time.
 */
public final class TriggerBotModule extends AacModule {
    private final Setting range;
    private final Setting delay;
    private final Setting onlyWhileHolding;
    private final Setting chance;
    private final Setting onlyWhileSprinting;
    private final Setting onlyWhileMoving;
    private final Setting swing;
    private final Setting weaponOnly;
    private final Setting playersOnly;

    private Rng rng = new Rng();
    private boolean targetInRange;
    private long currentTick;
    private boolean hasAttacked;
    private long lastAttackTick;

    /** Registers the trigger settings in display order. */
    public TriggerBotModule() {
        add(Setting.mode("mode", 0, "SINGLE", "MULTI"));
        range = add(Setting.number("range", 3.2, 1.0, 5.0, 0.1));
        delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
        onlyWhileHolding = add(Setting.bool("only_while_holding", false));
        chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
        onlyWhileSprinting = add(Setting.bool("only_while_sprinting", false));
        onlyWhileMoving = add(Setting.bool("only_while_moving", false));
        swing = add(Setting.bool("swing", false));
        weaponOnly = add(Setting.bool("weapon_only", false));
        playersOnly = add(Setting.bool("players_only", false));
    }

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "triggerbot";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /**
     * Records the target under the crosshair for a client tick. A target is present only when
     * targetPresent is true and distance is at most the configured range; every other callback
     * clears the current target state. The supplied tick is used by {@link #shouldAttack(GameApi)}.
     */
    public void onTarget(boolean targetPresent, double distance, long tickCount) {
        currentTick = tickCount;
        targetInRange = targetPresent && Double.isFinite(distance) && distance >= 0.0
                && distance <= range.asNumber();
    }

    /**
     * Returns whether the bridge should send an attack for the latest target callback. The
     * decision requires an enabled module, a world, the current target, the optional use key,
     * a successful chance roll, and the configured tick delay since the last approval, if any.
     * Returning true records the current target tick for later delay checks.
     */
    public boolean shouldAttack(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !targetInRange) {
            return false;
        }
        if (onlyWhileHolding.asBool() && !game.useKeyDown()) {
            return false;
        }
        if (onlyWhileSprinting.asBool() && !game.isSprinting()) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.isSprinting()) {
            return false;
        }
        if (hasAttacked && currentTick - lastAttackTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        if (swing.asBool()) {
            game.swing();
        }
        lastAttackTick = currentTick;
        hasAttacked = true;
        return true;
    }

    /** Returns true when trigger bot should only attack while holding a weapon. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    /** Returns true when trigger bot should ignore non-player entities. */
    public boolean isPlayersOnly() {
        return playersOnly.asBool();
    }

    @Override
    protected void onEnable() {
        clearState();
    }

    @Override
    protected void onDisable() {
        clearState();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        clearState();
    }

    private void clearState() {
        targetInRange = false;
        currentTick = 0L;
        hasAttacked = false;
        lastAttackTick = 0L;
    }
}
