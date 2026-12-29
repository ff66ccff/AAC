package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.function.BooleanSupplier;

/** Provides a configurable attack distance decision for the game bridge. */
public final class LagRangeModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting range = add(Setting.number("range", 3.3, 3.0, 5.0, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_STATIC;
                }
            }));
    private final Setting min = add(Setting.number("min", 3.0, 3.0, 5.0, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_LEGIT;
                }
            }));
    private final Setting max = add(Setting.number("max", 3.3, 3.0, 5.0, 0.05)
            .visibleWhen(new BooleanSupplier() {
                @Override
                public boolean getAsBoolean() {
                    return mode.asMode() == MODE_LEGIT;
                }
            }));
    private final Setting delay = add(Setting.number("delay", 50.0, 0.0, 300.0, 10.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "lag_range";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether the supplied distance is within the current hit range. */
    public boolean canHit(double distance, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !(distance > 0.0)) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0D)) {
            return false;
        }
        return distance <= effectiveRange();
    }

    /** Returns the configured static range or a fresh legit range sample. */
    public double effectiveRange() {
        if (mode.asMode() == MODE_STATIC) {
            return range.asNumber();
        }
        return rng.range(min.asNumber(), max.asNumber());
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng(System.nanoTime());
    }
}
