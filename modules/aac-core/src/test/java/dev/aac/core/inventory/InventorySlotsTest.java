package dev.aac.core.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests inventory slot ranges, mappings, coordinates, and distances. */
public class InventorySlotsTest {
    @Test
    public void constantsDescribeInventorySizes() {
        assertEquals(9, InventorySlots.HOTBAR_SIZE);
        assertEquals(36, InventorySlots.MAIN_SIZE);
        assertEquals(4, InventorySlots.ARMOR_SIZE);
        assertEquals(5, InventorySlots.CRAFT_SIZE);
    }

    @Test
    public void slotRangeChecksUseInclusiveBoundaries() {
        assertTrue(InventorySlots.isHotbar(0));
        assertTrue(InventorySlots.isHotbar(8));
        assertFalse(InventorySlots.isHotbar(-1));
        assertFalse(InventorySlots.isHotbar(9));

        assertTrue(InventorySlots.isMainInventory(9));
        assertTrue(InventorySlots.isMainInventory(35));
        assertFalse(InventorySlots.isMainInventory(8));
        assertFalse(InventorySlots.isMainInventory(36));

        assertTrue(InventorySlots.isArmor(36));
        assertTrue(InventorySlots.isArmor(39));
        assertFalse(InventorySlots.isArmor(35));
        assertFalse(InventorySlots.isArmor(40));
    }

    @Test
    public void hotbarIndicesMapToContainerSlots() {
        assertEquals(36, InventorySlots.containerSlotForHotbar(0));
        assertEquals(44, InventorySlots.containerSlotForHotbar(8));
    }

    @Test
    public void hotbarCenterUsesScreenCenterAndBottomOffset() {
        assertArrayEquals(new double[] {400.0D, 580.0D},
                InventorySlots.hotbarCenter(4, 800.0D, 600.0D, 40.0D), 0.0D);
        assertArrayEquals(new double[] {240.0D, 580.0D},
                InventorySlots.hotbarCenter(0, 800.0D, 600.0D, 40.0D), 0.0D);
        assertArrayEquals(new double[] {480.0D, 735.0D},
                InventorySlots.hotbarCenter(5, 900.0D, 750.0D, 30.0D), 0.0D);
    }

    @Test
    public void distanceIsAbsoluteSlotDifference() {
        assertEquals(0, InventorySlots.distanceToSlot(4, 4));
        assertEquals(7, InventorySlots.distanceToSlot(2, 9));
        assertEquals(7, InventorySlots.distanceToSlot(9, 2));
    }
}
