package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a configurable decision for saving a player from the void. */
public final class AntiVoidModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting height = add(Setting.number("height", 64.0, 16.0, 200.0, 4.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 10.0, 1.0));
    private final Setting minFallSpeed = add(Setting.number("min_fall_speed", 0.0, 0.0, 2.0, 0.05));
    private final Setting predictTicks = add(Setting.number("predict_ticks", 0.0, 0.0, 10.0, 1.0));
    private final Setting autoWater = add(Setting.bool("auto_water", false));
    private final Setting notifyOnSave = add(Setting.bool("notify_on_save", false));

    private Rng rng = new Rng();
    private long lastSaveTick = -1L;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "anti_void";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether a void-save action should run for the current fall. */
    public boolean shouldSave(boolean onGround, double y, double fallSpeed, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || onGround) {
            return false;
        }
        if (!Double.isFinite(y) || !Double.isFinite(fallSpeed)) {
            return false;
        }
        if (!(fallSpeed < 0.0)) {
            return false;
        }
        if (minFallSpeed.asNumber() > 0.0 && -fallSpeed < minFallSpeed.asNumber()) {
            return false;
        }
        double predictedY = y + fallSpeed * predictTicks.asInt();
        if (predictedY > height.asNumber()) {
            return false;
        }
        long tick = game.tickCount();
        if (lastSaveTick >= 0L && tick - lastSaveTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastSaveTick = tick;
        if (notifyOnSave.asBool()) {
            game.notify("AntiVoid: saving");
        }
        return true;
    }

    /** Returns whether the bridge should automatically use a water bucket when saved. */
    public boolean autoWater() {
        return autoWater.asBool();
    }

    @Override
    protected void onDisable() {
        lastSaveTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastSaveTick = -1L;
    }
}
