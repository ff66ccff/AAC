package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageEspModelTest {
    @Test
    void defaultTypesAreImmutableAndContainNamespacedStorageBlocks() {
        assertTrue(StorageEspModel.DEFAULT_TYPES.contains("minecraft:chest"));
        assertTrue(StorageEspModel.DEFAULT_TYPES.contains("minecraft:beacon"));
        assertEquals(10, StorageEspModel.DEFAULT_TYPES.size());
        assertThrows(UnsupportedOperationException.class,
                () -> StorageEspModel.DEFAULT_TYPES.add("minecraft:barrel"));
    }

    @Test
    void matchesExactDefaultTypesWithoutMatchingSimilarNames() {
        assertTrue(StorageEspModel.matches("minecraft:chest", null));
        assertTrue(StorageEspModel.matches("minecraft:trapped_chest", null));
        assertFalse(StorageEspModel.matches("minecraft:chest_trap", null));
        assertFalse(StorageEspModel.matches("minecraft:barrel", null));
    }

    @Test
    void normalizesCaseAndSpaces() {
        assertTrue(StorageEspModel.matches("  MINECRAFT:TRAPPED CHEST  ", null));
    }

    @Test
    void supportsUnnamespacedAllowedTypesByExactPath() {
        Set<String> allowed = new LinkedHashSet<String>();
        allowed.add("chest");
        assertTrue(StorageEspModel.matches("minecraft:chest", allowed));
        assertFalse(StorageEspModel.matches("minecraft:chest_trap", allowed));
        assertTrue(StorageEspModel.matches("chest", allowed));
    }

    @Test
    void rejectsNullAndBlankBlockIds() {
        assertFalse(StorageEspModel.matches(null, null));
        assertFalse(StorageEspModel.matches("   ", null));
        assertFalse(StorageEspModel.matches("minecraft:chest", Collections.<String>emptySet()));
    }

    @Test
    void returnsExpectedTracerColorsAndDistance() {
        assertEquals(0xFFFFAA00, StorageEspModel.tracerColor("minecraft:chest"));
        assertEquals(0xFFFFAA00, StorageEspModel.tracerColor("minecraft:trapped_chest"));
        assertEquals(0xFF00CCCC, StorageEspModel.tracerColor("minecraft:ender_chest"));
        assertEquals(0xFFFFFFFF, StorageEspModel.tracerColor("minecraft:furnace"));
        assertEquals(0xFFFFFFFF, StorageEspModel.tracerColor(null));
        assertEquals(48.0, StorageEspModel.defaultDistance(), 0.0);
    }
}
