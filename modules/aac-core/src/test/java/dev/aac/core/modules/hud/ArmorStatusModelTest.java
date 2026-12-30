package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmorStatusModelTest {
    @Test
    void computesClampedRoundedPercentagesAndDurability() {
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "Helm", 82, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.BOOTS, "Boots", 1, 3));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.CHESTPLATE, "Chest", 5, 0));

        assertEquals(82, model.durability(ArmorStatusModel.Slot.HELMET));
        assertEquals(82, model.percent(ArmorStatusModel.Slot.HELMET));
        assertEquals(33, model.percent(ArmorStatusModel.Slot.BOOTS));
        assertEquals(100, model.percent(ArmorStatusModel.Slot.CHESTPLATE));
        assertEquals(0, model.percent(ArmorStatusModel.Slot.LEGGINGS));
    }

    @Test
    void selectsColorsAtEachBoundaryAndForMissingSlots() {
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, null, 50, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.CHESTPLATE, null, 49, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.LEGGINGS, null, 20, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.BOOTS, null, 19, 100));

        assertEquals(Arrays.asList(ArmorStatusModel.Slot.HELMET, ArmorStatusModel.Slot.CHESTPLATE,
                ArmorStatusModel.Slot.LEGGINGS, ArmorStatusModel.Slot.BOOTS), model.equippedSlots());
        assertEquals(0xFF6FCF97, model.colorArgb(ArmorStatusModel.Slot.HELMET));
        assertEquals(0xFFF2C94C, model.colorArgb(ArmorStatusModel.Slot.CHESTPLATE));
        assertEquals(0xFFF2C94C, model.colorArgb(ArmorStatusModel.Slot.LEGGINGS));
        assertEquals(0xFFEB5757, model.colorArgb(ArmorStatusModel.Slot.BOOTS));
        model.clear(ArmorStatusModel.Slot.HELMET);
        assertEquals(0xFF8A93A8, model.colorArgb(ArmorStatusModel.Slot.HELMET));
    }

    @Test
    void formatsAllOptionCombinationsInSlotOrderAndFallsBackToSlotNames() {
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.BOOTS, " ", 30, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "", 82, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.LEGGINGS, "Pants", 50, 100));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.CHESTPLATE, " ", 0, 100));

        assertEquals(Arrays.asList("Helmet 82%", "Chestplate 0%", "Pants 50%", "Boots 30%"),
                model.lines(true, false));
        assertEquals(Arrays.asList("Helmet [========--]", "Chestplate [----------]",
                "Pants [=====-----]", "Boots [===-------]"), model.lines(false, true));
        assertEquals(Arrays.asList("Helmet 82% [========--]", "Chestplate 0% [----------]",
                "Pants 50% [=====-----]", "Boots 30% [===-------]"), model.lines(true, true));
        assertEquals(Arrays.asList("Helmet", "Chestplate", "Pants", "Boots"), model.lines(false, false));
    }

    @Test
    void replacesAndClearsItems() {
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "Old", 1, 10));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "New", 8, 10));
        model.set(null);
        assertEquals(8, model.durability(ArmorStatusModel.Slot.HELMET));

        model.clear(ArmorStatusModel.Slot.HELMET);
        assertEquals(0, model.durability(ArmorStatusModel.Slot.HELMET));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.BOOTS, "Boots", 1, 2));
        model.clearAll();
        assertEquals(0, model.percent(ArmorStatusModel.Slot.BOOTS));
        assertEquals(0, model.lines(true, true).size());
    }
}
