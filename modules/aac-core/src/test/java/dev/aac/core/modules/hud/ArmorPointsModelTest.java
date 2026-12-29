package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmorPointsModelTest {
    @Test
    void mapsSlotsToApproximatePoints() {
        assertEquals(2, ArmorPointsModel.pointsFor(ArmorStatusModel.Slot.HELMET));
        assertEquals(6, ArmorPointsModel.pointsFor(ArmorStatusModel.Slot.CHESTPLATE));
        assertEquals(5, ArmorPointsModel.pointsFor(ArmorStatusModel.Slot.LEGGINGS));
        assertEquals(2, ArmorPointsModel.pointsFor(ArmorStatusModel.Slot.BOOTS));
        assertEquals(0, ArmorPointsModel.pointsFor(null));
    }

    @Test
    void slotMappingDoesNotDependOnMutablePublicArray() {
        int original = ArmorPointsModel.POINTS[0];
        try {
            ArmorPointsModel.POINTS[0] = 99;
            assertEquals(2, ArmorPointsModel.pointsFor(ArmorStatusModel.Slot.HELMET));
        } finally {
            ArmorPointsModel.POINTS[0] = original;
        }
    }

    @Test
    void totalsEmptyPartialAndCompleteArmor() {
        ArmorStatusModel model = new ArmorStatusModel();
        assertEquals(0, ArmorPointsModel.total(model));

        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "Helm", 10, 20));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.LEGGINGS, "Leggings", 1, 20));
        assertEquals(7, ArmorPointsModel.total(model));

        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.CHESTPLATE, "Chest", 1, 20));
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.BOOTS, "Boots", 1, 20));
        assertEquals(ArmorPointsModel.maxTotal(), ArmorPointsModel.total(model));
    }

    @Test
    void ignoresPiecesWithNoRemainingDurability() {
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.CHESTPLATE, "Broken", 0, 20));
        assertEquals(0, ArmorPointsModel.total(model));
    }

    @Test
    void clampsDamageReductionToZeroThroughEightyPercent() {
        assertEquals(0.0D, ArmorPointsModel.armorReductionPercent(-3));
        assertEquals(28.0D, ArmorPointsModel.armorReductionPercent(7));
        assertEquals(80.0D, ArmorPointsModel.armorReductionPercent(20));
        assertEquals(80.0D, ArmorPointsModel.armorReductionPercent(25));
    }

    @Test
    void formatsPointsAndReduction() {
        assertEquals("7/15 (28%)", ArmorPointsModel.format(7));
        assertEquals("20/15 (80%)", ArmorPointsModel.format(20));
    }

    @Test
    void handlesNullModelAndReportsMaximumPoints() {
        assertEquals(0, ArmorPointsModel.total(null));
        assertEquals(15, ArmorPointsModel.maxTotal());
    }
}
