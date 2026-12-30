package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a timer speed multiplier decision for the game bridge. */
public final class TimerModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting speed = add(Setting.number("speed", 1.05, 1.0, 2.0, 0.05)
            .visibleWhen(() -> mode.asMode() == MODE_STATIC));
    private final Setting min = add(Setting.number("min", 1.0, 0.5, 1.5, 0.05)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting max = add(Setting.number("max", 1.1, 0.5, 2.0, 0.05)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting onlyWhileCombat = add(Setting.bool("only_while_combat", false));
    private final Setting pulseTicks = add(Setting.number("pulse_ticks", 0.0, 0.0, 20.0, 1.0));
    private final Setting pauseOnUse = add(Setting.bool("pause_on_use", false));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "timer";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the current timer speed multiplier. */
    public float speedMultiplier(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return 1.0f;
        }
        if (pauseOnUse.asBool() && game.useKeyDown()) {
            return 1.0f;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.backKeyDown()) {
            return 1.0f;
        }
        if (onlyWhileCombat.asBool() && !game.attackKeyDown() && game.playerHurtTime() <= 0) {
            return 1.0f;
        }
        int pulse = pulseTicks.asInt();
        if (pulse > 0 && (game.tickCount() / pulse) % 2L != 0L) {
            return 1.0f;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return 1.0f;
        }
        if (mode.asMode() == MODE_STATIC) {
            return (float) speed.asNumber();
        }
        double low = Math.min(min.asNumber(), max.asNumber());
        double high = Math.max(min.asNumber(), max.asNumber());
        return (float) rng.range(low, high);
    }
}
