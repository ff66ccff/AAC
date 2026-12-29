package dev.aac.core.modules.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Tests pure armor scoring and selection behavior. */
public class ArmorEvaluatorTest {
    @Test
    public void scoreHandlesNullAndEachContribution() {
        assertEquals(-1.0D, ArmorEvaluator.score(null), 0.0D);
        assertEquals(0.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.HELMET,
                0, 0, 0, 10, false)), 0.0D);
        assertEquals(10.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.HELMET,
                0, 1, 0, 10, false)), 0.0D);
        assertEquals(6.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.HELMET,
                1, 0, 0, 10, false)), 0.0D);
        assertEquals(4.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.HELMET,
                0, 0, 5, 10, false)), 0.0D);
        assertEquals(20.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.HELMET,
                0, 0, 0, 10, true)), 0.0D);
    }

    @Test
    public void scoreHandlesDurabilityBounds() {
        assertEquals(8.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.BOOTS,
                0, 0, 0, 0, false)), 0.0D);
        assertEquals(8.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.BOOTS,
                0, 0, 100, 50, false)), 0.0D);
        assertEquals(0.0D, ArmorEvaluator.score(item(ArmorEvaluator.Slot.BOOTS,
                0, 0, -5, 50, false)), 0.0D);
    }

    @Test
    public void isBetterChecksNullSlotAndStrictScore() {
        ArmorEvaluator.Item current = item(ArmorEvaluator.Slot.HELMET, 0, 1, 5, 10, false);
        assertTrue(ArmorEvaluator.isBetter(item(ArmorEvaluator.Slot.BOOTS,
                0, 0, 0, 0, false), null));
        assertFalse(ArmorEvaluator.isBetter(null, null));
        assertFalse(ArmorEvaluator.isBetter(item(ArmorEvaluator.Slot.BOOTS,
                5, 10, 10, 10, true), current));
        assertFalse(ArmorEvaluator.isBetter(item(ArmorEvaluator.Slot.HELMET,
                0, 1, 5, 10, false), current));
        assertTrue(ArmorEvaluator.isBetter(item(ArmorEvaluator.Slot.HELMET,
                0, 2, 5, 10, false), current));
    }

    @Test
    public void compareReturnsAllThreeOutcomesAndTreatsNullAsWorst() {
        ArmorEvaluator.Item good = item(ArmorEvaluator.Slot.HELMET, 0, 2, 10, 10, false);
        ArmorEvaluator.Item poor = item(ArmorEvaluator.Slot.HELMET, 0, 1, 10, 10, false);
        ArmorEvaluator.Item tie = item(ArmorEvaluator.Slot.BOOTS, 0, 2, 10, 10, false);
        assertEquals(-1, ArmorEvaluator.compare(good, poor));
        assertEquals(1, ArmorEvaluator.compare(poor, good));
        assertEquals(0, ArmorEvaluator.compare(good, tie));
        assertEquals(-1, ArmorEvaluator.compare(good, null));
        assertEquals(1, ArmorEvaluator.compare(null, good));
        assertEquals(0, ArmorEvaluator.compare(null, null));
    }

    @Test
    public void bestLoadoutSkipsNullsAndKeepsBestPerSlot() {
        ArmorEvaluator.Item weakHelmet = item(ArmorEvaluator.Slot.HELMET, 0, 1, 5, 10, false);
        ArmorEvaluator.Item strongHelmet = item(ArmorEvaluator.Slot.HELMET, 0, 2, 5, 10, false);
        ArmorEvaluator.Item chest = item(ArmorEvaluator.Slot.CHESTPLATE, 0, 3, 5, 10, false);
        ArmorEvaluator.Item legs = item(ArmorEvaluator.Slot.LEGGINGS, 0, 2, 5, 10, false);
        ArmorEvaluator.Item boots = item(ArmorEvaluator.Slot.BOOTS, 0, 1, 5, 10, false);
        Map<ArmorEvaluator.Slot, ArmorEvaluator.Item> loadout = ArmorEvaluator.bestLoadout(
                Arrays.asList(null, weakHelmet, chest, strongHelmet, legs, boots));
        assertEquals(4, loadout.size());
        assertTrue(loadout.get(ArmorEvaluator.Slot.HELMET) == strongHelmet);
        assertTrue(loadout.get(ArmorEvaluator.Slot.CHESTPLATE) == chest);
        assertTrue(loadout.get(ArmorEvaluator.Slot.LEGGINGS) == legs);
        assertTrue(loadout.get(ArmorEvaluator.Slot.BOOTS) == boots);
        assertThrows(UnsupportedOperationException.class, () -> loadout.clear());
    }

    @Test
    public void bestLoadoutReturnsImmutableEmptyMapForEmptyOrNullInput() {
        assertTrue(ArmorEvaluator.bestLoadout(null).isEmpty());
        assertTrue(ArmorEvaluator.bestLoadout(Collections.<ArmorEvaluator.Item>emptyList()).isEmpty());
    }

    @Test
    public void upgradePlanSelectsEligibleBestItemsInSlotOrder() {
        ArmorEvaluator.Item equippedHelmet = item(ArmorEvaluator.Slot.HELMET, 0, 3, 10, 10, false);
        ArmorEvaluator.Item weakUpgrade = item(ArmorEvaluator.Slot.HELMET, 0, 4, 10, 10, false);
        ArmorEvaluator.Item bestUpgrade = item(ArmorEvaluator.Slot.HELMET, 0, 5, 10, 10, false);
        ArmorEvaluator.Item unchangedChest = item(ArmorEvaluator.Slot.CHESTPLATE, 0, 4, 10, 10, false);
        ArmorEvaluator.Item weakerChest = item(ArmorEvaluator.Slot.CHESTPLATE, 0, 3, 10, 10, false);
        ArmorEvaluator.Item newBoots = item(ArmorEvaluator.Slot.BOOTS, 0, 1, 10, 10, false);
        Map<ArmorEvaluator.Slot, ArmorEvaluator.Item> equipped =
                new EnumMap<ArmorEvaluator.Slot, ArmorEvaluator.Item>(ArmorEvaluator.Slot.class);
        equipped.put(ArmorEvaluator.Slot.HELMET, equippedHelmet);
        equipped.put(ArmorEvaluator.Slot.CHESTPLATE, unchangedChest);
        List<ArmorEvaluator.Item> plan = ArmorEvaluator.upgradePlan(equipped,
                Arrays.asList(newBoots, weakerChest, weakUpgrade, bestUpgrade, unchangedChest, null));
        assertEquals(2, plan.size());
        assertTrue(plan.get(0) == bestUpgrade);
        assertTrue(plan.get(1) == newBoots);
        assertThrows(UnsupportedOperationException.class, () -> plan.clear());
    }

    @Test
    public void upgradePlanTreatsNullEquippedAsEmpty() {
        ArmorEvaluator.Item boots = item(ArmorEvaluator.Slot.BOOTS, 0, 1, 5, 10, false);
        ArmorEvaluator.Item helmet = item(ArmorEvaluator.Slot.HELMET, 0, 1, 5, 10, false);
        List<ArmorEvaluator.Item> plan = ArmorEvaluator.upgradePlan(null,
                Arrays.asList(boots, helmet, boots));
        assertEquals(2, plan.size());
        assertTrue(plan.get(0) == helmet);
        assertTrue(plan.get(1) == boots);
    }

    private static ArmorEvaluator.Item item(ArmorEvaluator.Slot slot, int tier, int defense,
                                             int durability, int maxDurability, boolean unbreakable) {
        return new ArmorEvaluator.Item(slot, "item", tier, defense, durability, maxDurability,
                unbreakable);
    }
}
