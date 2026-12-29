package dev.aac.core.modules.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.aac.core.modules.inventory.InventorySortModel.Item;

/** Tests item priorities, stable sorting, and repeated-name drop plans. */
public class InventorySortModelTest {
    private final InventorySortModel model = new InventorySortModel();

    @Test
    public void assignsCategoryPriorities() {
        assertEquals(3, InventorySortModel.priority(item("Sword", "weapon", 1, 50)));
        assertEquals(2, InventorySortModel.priority(item("Hat", "armor", 1, 50)));
        assertEquals(1, InventorySortModel.priority(item("Apple", "food", 1, 50)));
        assertEquals(1, InventorySortModel.priority(item("Stone", "block", 1, 50)));
        assertEquals(0, InventorySortModel.priority(item("Rot", "junk", 1, 50)));
        assertEquals(1, InventorySortModel.priority(item("Thing", "other", 1, 50)));
        assertEquals(1, InventorySortModel.priority(null));
    }

    @Test
    public void sortsByPriorityThenNameCountAndDurability() {
        Item lowCount = item("Axe", "weapon", 2, 20);
        Item highCount = item("Axe", "weapon", 9, 10);
        Item durable = item("Axe", "weapon", 9, 90);
        Item armor = item("Helmet", "armor", 1, 50);
        Item food = item("Apple", "food", 1, 50);
        Item junk = item("Scrap", "junk", 1, 50);
        List<Item> input = Arrays.asList(junk, food, armor, durable, lowCount,
                item("Bow", "weapon", 1, 50), highCount);

        List<Item> sorted = model.sort(input);

        assertEquals(Arrays.asList(durable, highCount, lowCount,
                input.get(5), armor, food, junk), sorted);
    }

    @Test
    public void returnsNewListAndPreservesStableOrderForEqualKeys() {
        Item first = item("Same", "food", 4, 70);
        Item second = item("Same", "block", 4, 70);
        List<Item> input = new ArrayList<Item>(Arrays.asList(first, second));

        List<Item> sorted = model.sort(input);

        assertNotSame(input, sorted);
        assertSame(first, sorted.get(0));
        assertSame(second, sorted.get(1));
        assertSame(first, input.get(0));
        assertSame(second, input.get(1));
    }

    @Test
    public void dropPlanKeepsFirstItemsPerExactNameAndSortsIndexes() {
        List<Item> items = Arrays.asList(item("Bow", "weapon", 1, 1),
                item("Apple", "food", 1, 1), item("Bow", "weapon", 2, 2),
                item("bow", "weapon", 3, 3), item("Apple", "food", 4, 4));

        assertEquals(Arrays.asList(Integer.valueOf(2), Integer.valueOf(4)),
                model.dropPlan(items, 1));
    }

    @Test
    public void clampsNegativeKeepLimitAndGroupsEmptyNames() {
        List<Item> items = Arrays.asList(item(null, "junk", 1, 1),
                item("", "food", 1, 1), item("Named", "block", 1, 1));

        assertEquals(Collections.singletonList(Integer.valueOf(1)),
                model.dropPlan(items, 1));
        assertEquals(Arrays.asList(Integer.valueOf(0), Integer.valueOf(1), Integer.valueOf(2)),
                model.dropPlan(items, -3));
    }

    @Test
    public void clampsItemValuesAndHandlesNullLists() {
        Item clamped = item(null, null, -5, 140.0);
        Item lower = item("", "", 0, -12.0);
        Item undefinedDurability = item("", "", 0, Double.NaN);

        assertEquals("", clamped.name);
        assertEquals("", clamped.category);
        assertEquals(0, clamped.count);
        assertEquals(100.0, clamped.durabilityPercent);
        assertEquals(0.0, lower.durabilityPercent);
        assertEquals(0.0, undefinedDurability.durabilityPercent);
        assertTrue(model.sort(null).isEmpty());
        assertTrue(model.dropPlan(null, 1).isEmpty());
        assertTrue(model.sort(Collections.<Item>emptyList()).isEmpty());
    }

    @Test
    public void placesNullItemsLastAndCountsThemInEmptyNameGroup() {
        Item named = item("Apple", "food", 1, 1);
        List<Item> sorted = model.sort(Arrays.asList(null, named));

        assertSame(named, sorted.get(0));
        assertEquals(null, sorted.get(1));
        assertEquals(Collections.singletonList(Integer.valueOf(1)),
                model.dropPlan(Arrays.asList(null, item("", "food", 1, 1)), 1));
    }

    private static Item item(String name, String category, int count, double durability) {
        return new Item(name, category, count, durability);
    }
}
