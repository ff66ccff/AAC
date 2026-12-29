package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests for item ESP visibility and identifier normalization. */
final class ItemEspModelTest {
    @Test
    void showAllItemsAcceptsAnyNonNullIdentifier() {
        assertTrue(ItemEspModel.shouldShow("minecraft:dirt", true, false));
        assertTrue(ItemEspModel.shouldShow("", true, true));
        assertFalse(ItemEspModel.shouldShow(null, true, true));
    }

    @Test
    void onlyValuableMatchesNormalizedValuableIds() {
        assertTrue(ItemEspModel.shouldShow("minecraft:diamond", false, true));
        assertTrue(ItemEspModel.shouldShow(" MINECRAFT:GOLD INGOT ", false, true));
        assertFalse(ItemEspModel.shouldShow("minecraft:dirt", false, true));
        assertFalse(ItemEspModel.shouldShow(null, false, true));
    }

    @Test
    void noFilterOptionsHideItems() {
        assertFalse(ItemEspModel.shouldShow("minecraft:diamond", false, false));
        assertFalse(ItemEspModel.shouldShow(null, false, false));
    }

    @Test
    void normalizesWhitespaceCaseAndSpaces() {
        assertEquals("minecraft:gold_ingot", ItemEspModel.normalize("  MINECRAFT:Gold Ingot  "));
        assertEquals("", ItemEspModel.normalize(null));
        assertEquals("", ItemEspModel.normalize(" \t\n "));
    }

    @Test
    void valuableSetIsImmutableAndHasExpectedEntries() {
        assertEquals(10, ItemEspModel.VALUABLE.size());
        assertTrue(ItemEspModel.VALUABLE.contains("minecraft:elytra"));
        assertThrows(UnsupportedOperationException.class,
                () -> ItemEspModel.VALUABLE.add("minecraft:dirt"));
        assertThrows(UnsupportedOperationException.class,
                () -> ItemEspModel.VALUABLE.remove("minecraft:diamond"));
        assertEquals(Collections.unmodifiableSet(ItemEspModel.VALUABLE), ItemEspModel.VALUABLE);
    }

    @Test
    void valuableMatchingAcceptsBareAndPrefixedIdentifiers() {
        assertTrue(ItemEspModel.shouldShow("diamond", false, true));
        assertTrue(ItemEspModel.shouldShow(" Golden Apple ", false, true));
        assertFalse(ItemEspModel.shouldShow("dirt", false, true));
        assertEquals("diamond", ItemEspModel.key("minecraft:diamond"));
        assertEquals("golden_apple", ItemEspModel.key(" GOLDEN APPLE "));
        assertEquals("", ItemEspModel.key(null));
    }
}
