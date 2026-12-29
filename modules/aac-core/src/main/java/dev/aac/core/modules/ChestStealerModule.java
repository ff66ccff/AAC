package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Selects the next eligible container slot for the game bridge to take. */
public final class ChestStealerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "FAST"));
    private final Setting delay = add(Setting.number("delay", 2.0, 0.0, 20.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting onlyValuable = add(Setting.bool("only_valuable", false));

    private Rng rng = new Rng();
    private long lastTakeTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "chest_stealer";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the first eligible slot at or after startSlot, wrapping once. */
    public int nextSlot(int[] itemValues, int startSlot, GameApi game) {
        if (!isEnabled() || itemValues == null || itemValues.length == 0 || game == null) {
            return -1;
        }

        int length = itemValues.length;
        int first = startSlot % length;
        if (first < 0) {
            first += length;
        }
        int selected = -1;
        for (int offset = 0; offset < length; offset++) {
            int slot = (first + offset) % length;
            int value = itemValues[slot];
            if (value > 0 && (!onlyValuable.asBool() || value >= 10)) {
                selected = slot;
                break;
            }
        }
        if (selected < 0 || isCoolingDown(game.tickCount())) {
            return -1;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return -1;
        }

        lastTakeTick = game.tickCount();
        return selected;
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private boolean isCoolingDown(long tick) {
        return lastTakeTick != Long.MIN_VALUE && tick - lastTakeTick < delay.asInt();
    }

    private void resetCooldown() {
        lastTakeTick = Long.MIN_VALUE;
    }
}
