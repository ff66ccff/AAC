package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.modules.inventory.InventoryCleanerModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.List;

/** Selects excess inventory stacks subject to a drop chance and tick delay. */
public final class InventoryCleanerModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "FAST"));
    private final Setting keep = add(Setting.number("keep", 1, 0, 5, 1));
    private final Setting delay = add(Setting.number("delay", 2, 0, 20, 1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0, 100, 5));

    private Rng rng = new Rng();
    private long tickCount;
    private long lastDropTick = -1L;

    @Override
    public String id() {
        return "inventory_cleaner";
    }

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    @Override
    public void onTick(GameApi game) {
        tickCount = game.tickCount();
    }

    /** Returns slots in encounter order and starts the cooldown only for a nonempty result. */
    public int[] slotsToDrop(List<InventoryCleanerModel.Entry> entries) {
        if (!isEnabled() || !rng.chance(chance.asNumber() / 100.0)) {
            return new int[0];
        }
        if (lastDropTick >= 0L && tickCount - lastDropTick < delay.asInt()) {
            return new int[0];
        }
        int[] slots = InventoryCleanerModel.slotsToDrop(entries, keep.asInt());
        if (slots.length > 0) {
            lastDropTick = tickCount;
        }
        return slots;
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private void resetCooldown() {
        tickCount = 0L;
        lastDropTick = -1L;
    }
}
