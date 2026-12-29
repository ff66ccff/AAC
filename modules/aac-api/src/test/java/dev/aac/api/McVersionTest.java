package dev.aac.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McVersionTest {
    @Test
    void parsesFullAndShortVersions() {
        McVersion full = McVersion.parse(" 1.8.9 ");
        assertEquals(1, full.major());
        assertEquals(8, full.minor());
        assertEquals(9, full.patch());
        assertEquals("1.8.9", full.toString());
        assertEquals("1.8.9", full.id());

        assertEquals(new McVersion(26, 2, 0), McVersion.parse("26.2"));
        assertEquals(new McVersion(1, 0, 0), McVersion.parse("1"));
        assertEquals(new McVersion(1, 20, 4), McVersion.parse("Minecraft 1.20.4"));
    }

    @Test
    void rejectsNullAndTextWithoutVersionDigits() {
        assertThrows(IllegalArgumentException.class, () -> McVersion.parse(null));
        assertThrows(IllegalArgumentException.class, () -> McVersion.parse(""));
        assertThrows(IllegalArgumentException.class, () -> McVersion.parse("  "));
        assertThrows(IllegalArgumentException.class, () -> McVersion.parse("release"));
    }

    @Test
    void classifiesLegacyBoundaryVersions() {
        McVersion legacy = new McVersion(1, 12, 2);
        McVersion boundary = new McVersion(1, 13, 0);
        McVersion olderMajor = new McVersion(0, 99, 99);

        assertTrue(legacy.isLegacy());
        assertFalse(legacy.isModern());
        assertFalse(boundary.isLegacy());
        assertTrue(boundary.isModern());
        assertFalse(olderMajor.isLegacy());
        assertTrue(olderMajor.isModern());
    }

    @Test
    void comparesVersionsAndImplementsValueEquality() {
        McVersion older = new McVersion(1, 8, 9);
        McVersion same = new McVersion(1, 8, 9);
        McVersion newerPatch = new McVersion(1, 8, 10);
        McVersion newerMinor = new McVersion(1, 9, 0);
        McVersion newerMajor = new McVersion(2, 0, 0);

        assertEquals(0, older.compareTo(same));
        assertTrue(older.compareTo(newerPatch) < 0);
        assertTrue(newerPatch.compareTo(newerMinor) < 0);
        assertTrue(newerMinor.compareTo(newerMajor) < 0);
        assertEquals(older, same);
        assertEquals(older.hashCode(), same.hashCode());
        assertNotEquals(older, newerPatch);
        assertNotEquals(older, null);
        assertNotEquals(older, "1.8.9");
    }

    @Test
    void preservesExplicitConstructorValues() {
        McVersion version = new McVersion(3, 4, 5);

        assertEquals(3, version.major());
        assertEquals(4, version.minor());
        assertEquals(5, version.patch());
        assertEquals("3.4.5", version.toString());
    }
}