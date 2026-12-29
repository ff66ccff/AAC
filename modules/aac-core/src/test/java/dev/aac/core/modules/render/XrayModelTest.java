package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;

import org.junit.jupiter.api.Test;

/** Tests X-ray visibility and block ID normalization. */
class XrayModelTest {
    @Test
    void disabledShowsEveryBlockEvenWithoutAName() {
        assertTrue(XrayModel.isVisible("minecraft:stone", true, false));
        assertTrue(XrayModel.isVisible("minecraft:glass", false, false));
        assertTrue(XrayModel.isVisible(null, false, false));
        assertTrue(XrayModel.isVisible(" \t", true, false));
    }

    @Test
    void defaultsContainExactlySevenOreIds() {
        assertEquals(new HashSet<String>(Arrays.asList(
                "minecraft:diamond_ore", "minecraft:iron_ore", "minecraft:gold_ore",
                "minecraft:coal_ore", "minecraft:emerald_ore", "minecraft:redstone_ore",
                "minecraft:lapis_ore")), XrayModel.DEFAULT_VISIBLE);
    }

    @Test
    void enabledShowsOnlyListedBlocksRegardlessOfOpacity() {
        for (String id : XrayModel.DEFAULT_VISIBLE) {
            assertTrue(XrayModel.isVisible(id, true, true), id);
            assertTrue(XrayModel.isVisible(id, false, true), id);
        }
        assertFalse(XrayModel.isVisible("minecraft:stone", true, true));
        assertFalse(XrayModel.isVisible("minecraft:glass", false, true));
        assertFalse(XrayModel.isVisible("other:diamond_ore", true, true));
    }

    @Test
    void enabledRejectsNullEmptyAndBlankNames() {
        assertFalse(XrayModel.isVisible(null, true, true));
        assertFalse(XrayModel.isVisible("", false, true));
        assertFalse(XrayModel.isVisible(" \t\n", true, true));
    }

    @Test
    void enabledMatchesIdsIgnoringCase() {
        assertTrue(XrayModel.isVisible("MINECRAFT:IRON_ORE", true, true));
        assertTrue(XrayModel.isVisible("Minecraft:Diamond_Ore", false, true));
    }

    @Test
    void enabledMatchesSpaceSeparatedNamesOnlyAfterNormalization() {
        String raw = "Minecraft:Diamond Ore";
        assertFalse(XrayModel.isVisible(raw, true, true));
        assertTrue(XrayModel.isVisible(XrayModel.normalizeId(raw), true, true));
    }

    @Test
    void normalizeIdTrimsLowercasesAndReplacesEachSpace() {
        assertEquals("minecraft:iron_ore", XrayModel.normalizeId("\tMinecraft:IRON Ore  "));
        assertEquals("two__spaces", XrayModel.normalizeId("Two  Spaces"));
    }

    @Test
    void normalizeIdReturnsEmptyForMissingOrBlankInput() {
        assertEquals("", XrayModel.normalizeId(null));
        assertEquals("", XrayModel.normalizeId(""));
        assertEquals("", XrayModel.normalizeId(" \t\n"));
    }

    @Test
    void defaultsCannotBeModified() {
        assertThrows(UnsupportedOperationException.class,
                () -> XrayModel.DEFAULT_VISIBLE.add("minecraft:stone"));
        assertThrows(UnsupportedOperationException.class,
                () -> XrayModel.DEFAULT_VISIBLE.remove("minecraft:iron_ore"));
    }
}
