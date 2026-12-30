package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.function.BooleanSupplier;

/** Provides a reach decision for the game bridge before an attack is sent. */
public final class ReachModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting range = add(Setting.number("range", 3.1, 3.0, 4.0, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_STATIC;
                }
            }));
    private final Setting min = add(Setting.number("min", 3.0, 3.0, 3.5, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_LEGIT;
                }
            }));
    private final Setting max = add(Setting.number("max", 3.2, 3.0, 4.0, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_LEGIT;
                }
            }));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting sprintOnly = add(Setting.bool("sprint_only", false));
    private final Setting movingOnly = add(Setting.bool("moving_only", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", false));
    private final Setting weaponOnly = add(Setting.bool("weapon_only", false));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "reach";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether the supplied distance is within the current reach decision. */
    public boolean canReach(double distance, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !(distance > 0.0)) {
            return false;
        }
        if (sprintOnly.asBool() && !game.isSprinting()) {
            return false;
        }
        if (movingOnly.asBool() && !game.forwardKeyDown() && !game.isSprinting()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        return distance <= effectiveReach();
    }

    /** Returns the reach distance for this getMouseOver override, or a negative value to skip. */
    public double rayReach(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return -1.0;
        }
        if (sprintOnly.asBool() && !game.isSprinting()) {
            return -1.0;
        }
        if (movingOnly.asBool() && !game.forwardKeyDown() && !game.isSprinting()) {
            return -1.0;
        }
        if (weaponOnly.asBool() && !game.holdingWeapon()) {
            return -1.0;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return -1.0;
        }
        return effectiveReach();
    }

    /** Returns true when reach checks should ignore line-of-sight blockers. */
    public boolean reachesThroughWalls() {
        return throughWalls.asBool();
    }

    /** Returns true when the extended reach is restricted to weapon items. */
    public boolean isWeaponOnly() {
        return weaponOnly.asBool();
    }

    /** Returns true when reach checks only apply while targeting an entity. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
    }

    /** Returns the configured static reach or a fresh uniform legit reach sample. */
    public double effectiveReach() {
        if (mode.asMode() == MODE_STATIC) {
            return range.asNumber();
        }
        double low = Math.min(min.asNumber(), max.asNumber());
        double high = Math.max(min.asNumber(), max.asNumber());
        return rng.range(low, high);
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng(System.nanoTime());
    }
}
