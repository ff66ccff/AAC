package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class CbBridgeInventoryTest {

    @Test
    void normalizeItemRemovesFormattingAndNormalizesCaseAndMinecraftPrefix() {
        assertEquals("diamond_sword", CbBridge.normalizeItem("\u00a7aDIAMOND Sword"));
        assertEquals("diamond_sword", CbBridge.normalizeItem(" MINECRAFT:Diamond-Sword "));
        assertEquals("golden_apple", CbBridge.normalizeItem("golden__apple"));
    }

    @Test
    void normalizeItemHandlesNullAndEmptyInput() {
        assertEquals("", CbBridge.normalizeItem(null));
        assertEquals("", CbBridge.normalizeItem(" \t "));
    }

    @Test
    void matchesItemUsesNormalizedSubstringAndRejectsEmptyKeywords() throws Exception {
        assertTrue(matchesItem("§6Enchanted Golden Apple", "golden_apple"));
        assertTrue(matchesItem("minecraft:diamond_sword", "SWORD"));
        assertFalse(matchesItem("diamond_sword", ""));
        assertFalse(matchesItem("diamond_sword", "---"));
        assertFalse(matchesItem(null, "sword"));
    }

    @Test
    void findMatchingHotbarSlotReturnsFirstMatchWithinHotbar() {
        assertEquals(1, CbBridge.findMatchingHotbarSlot(
                new String[]{"stone", "minecraft:Golden Apple", "golden apple"}, "golden_apple"));
        assertEquals(-1, CbBridge.findMatchingHotbarSlot(new String[]{"stone", "dirt"}, "sword"));
        assertEquals(-1, CbBridge.findMatchingHotbarSlot(null, "sword"));
        assertEquals(-1, CbBridge.findMatchingHotbarSlot(new String[0], "sword"));
    }

    @Test
    void findMatchingHotbarSlotIgnoresEntriesAfterNine() {
        String[] names = new String[12];
        names[9] = "diamond sword";
        assertEquals(-1, CbBridge.findMatchingHotbarSlot(names, "sword"));
        names[8] = "diamond sword";
        assertEquals(8, CbBridge.findMatchingHotbarSlot(names, "sword"));
    }

    @Test
    void armorStatsReadsFakeStackAndChecksArmorSlotMapping() throws Exception {
        CbBridge bridge = new CbBridge();
        FakeStack helmet = new FakeStack(100, 25, "Leather Cap");

        Object stats = armorStats(bridge, helmet, 298, 3);

        assertNotNull(stats);
        assertEquals("Leather Cap", stat(stats, "name"));
        assertEquals(0, stat(stats, "tier"));
        assertEquals(1, stat(stats, "defense"));
        assertEquals(75, stat(stats, "durability"));
        assertEquals(100, stat(stats, "maxDurability"));
        assertEquals(75, stat(stats, "percent"));
        assertNull(armorStats(bridge, helmet, 298, 0));
        assertNull(armorStats(bridge, helmet, 297, 3));
        assertNull(armorStats(bridge, helmet, 318, 3));
    }

    @Test
    void armorStatsClampsBrokenDurabilityAndUsesSafeDefaults() throws Exception {
        CbBridge bridge = new CbBridge();

        Object unknownDurability = armorStats(bridge, new FakeStack(0, 99, null), 298, 3);
        assertNotNull(unknownDurability);
        assertEquals("", stat(unknownDurability, "name"));
        assertEquals(1, stat(unknownDurability, "durability"));
        assertEquals(1, stat(unknownDurability, "maxDurability"));
        assertEquals(100, stat(unknownDurability, "percent"));

        Object overDamaged = armorStats(bridge, new FakeStack(100, 150, "Broken Cap"), 298, 3);
        assertNotNull(overDamaged);
        assertEquals(0, stat(overDamaged, "durability"));
        assertEquals(100, stat(overDamaged, "maxDurability"));
        assertEquals(0, stat(overDamaged, "percent"));
    }

    private static boolean matchesItem(String name, String keyword) throws Exception {
        Method method = CbBridge.class.getDeclaredMethod("matchesItem", String.class, String.class);
        method.setAccessible(true);
        return (Boolean) method.invoke(null, name, keyword);
    }

    private static Object armorStats(CbBridge bridge, Object stack, int id, int slot) throws Exception {
        Field names = CbBridge.class.getDeclaredField("n");
        names.setAccessible(true);
        if (names.get(bridge) == null) names.set(bridge, CbNames.V_2026_11_0);
        Method method = CbBridge.class.getDeclaredMethod("armorStats", Object.class, int.class, int.class);
        method.setAccessible(true);
        return method.invoke(bridge, stack, id, slot);
    }

    @Test
    void armorStatsReadsFakeStackWith2026_12_3Names() throws Exception {
        CbBridge bridge = new CbBridge();
        Field names = CbBridge.class.getDeclaredField("n");
        names.setAccessible(true);
        names.set(bridge, CbNames.V_2026_12_3);
        FakeStackNew helmet = new FakeStackNew(100, 25, "Leather Cap");

        Object stats = armorStats(bridge, helmet, 298, 3);

        assertNotNull(stats);
        assertEquals("Leather Cap", stat(stats, "name"));
        assertEquals(75, stat(stats, "durability"));
        assertEquals(100, stat(stats, "maxDurability"));
    }

    private static final class FakeStackNew {
        private final int max, damage;
        private final String name;

        FakeStackNew(int max, int damage, String name) {
            this.max = max;
            this.damage = damage;
            this.name = name;
        }

        public int IllllIIIIIIlIIlIlIIllllIl() { return max; }
        public int IllllIlIlIIIlIIIIlIlllIII() { return damage; }
        public String IlllIlllIlllIIlIIIlIIIIIl() { return name; }
    }

    private static Object stat(Object stats, String name) throws Exception {
        Field field = stats.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(stats);
    }

    private static final class FakeStack {
        private final int max, damage;
        private final String name;

        FakeStack(int max, int damage, String name) {
            this.max = max;
            this.damage = damage;
            this.name = name;
        }

        public int IllIIIIllIIlIIIllIIllIlll() { return max; }
        public int IlIlIlIIlIIllIIIlllIIlIII() { return damage; }
        public String IlIlIllllIIIllIlIlIIlIllI() { return name; }
    }
}
