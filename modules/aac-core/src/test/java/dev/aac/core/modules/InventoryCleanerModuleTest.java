package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.inventory.InventoryCleanerModel.Entry;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests inventory selection and the conditions that allow a drop. */
class InventoryCleanerModuleTest {
    private final InventoryCleanerModule module = new InventoryCleanerModule();
    private final List<Entry> entries = Arrays.asList(
            new Entry(3, "Stone", 64, false, false),
            new Entry(8, "stone", 12, false, false),
            new Entry(5, "Dirt", 1, false, false),
            new Entry(2, "Stone", 32, false, false));

    @Test
    void registersInventoryCleanerWithExpectedDefaults() {
        assertEquals("inventory_cleaner", module.id());
        assertEquals(Category.INVENTORY, module.category());
        assertArrayEquals(new String[] {"LEGIT", "FAST"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(1, module.setting("keep").asInt());
        assertEquals(2, module.setting("delay").asInt());
        assertEquals(100.0, module.setting("chance").asNumber());
    }

    @Test
    void disabledModuleReturnsNoSlots() {
        assertArrayEquals(new int[0], module.slotsToDrop(entries));
    }

    @Test
    void zeroChanceSkipsDropWithoutStartingCooldown() {
        module.setEnabled(true);
        module.setting("chance").setNumber(0);
        assertArrayEquals(new int[0], module.slotsToDrop(entries));
        module.setting("chance").setNumber(100);
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
    }

    @Test
    void usesSeededChanceOncePerSelectionWithZeroDelay() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0);
        module.setting("chance").setNumber(25);
        module.setRngForTests(new Rng(7L));
        Rng expected = new Rng(7L);
        for (int i = 0; i < 20; i++) {
            int[] slots = expected.chance(0.25) ? new int[] {8, 2} : new int[0];
            assertArrayEquals(slots, module.slotsToDrop(entries));
        }
    }

    @Test
    void cooldownExpiresAtConfiguredGameTick() {
        FakeGame game = new FakeGame();
        game.ticks = 40;
        module.setEnabled(true);
        module.setting("delay").setNumber(3);
        module.onTick(game);
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
        assertArrayEquals(new int[0], module.slotsToDrop(entries));
        game.ticks += 2;
        module.onTick(game);
        assertArrayEquals(new int[0], module.slotsToDrop(entries));
        game.tick();
        module.onTick(game);
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
    }

    @Test
    void appliesKeepPerTypeAndPreservesModelOrder() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0);
        module.setting("keep").setNumber(2);
        assertArrayEquals(new int[] {2}, module.slotsToDrop(entries));
        module.setting("keep").setNumber(0);
        assertArrayEquals(new int[] {3, 8, 5, 2}, module.slotsToDrop(entries));
    }

    @Test
    void emptySelectionDoesNotStartCooldown() {
        module.setEnabled(true);
        assertArrayEquals(new int[0], module.slotsToDrop(entries.subList(0, 1)));
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
    }

    @Test
    void worldLeaveAndDisableClearCooldown() {
        module.setEnabled(true);
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
        module.onWorldLeave(new FakeGame());
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
        module.setEnabled(false);
        module.setEnabled(true);
        assertArrayEquals(new int[] {8, 2}, module.slotsToDrop(entries));
    }
}
