package dev.aac.game;

import dev.aac.core.modules.AutoToolModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class EnchantmentPreferenceTest {
    public static int level(int enchantment, Object stack) {
        if (stack == null) throw new IllegalArgumentException();
        if (enchantment == 0) return 4;
        return enchantment == 32 ? 3 : enchantment == 35 ? 2 : 0;
    }

    @Test
    void protectionOnlyChangesRankingWhenRequested() throws Exception {
        Method method = getClass().getMethod("level", int.class, Object.class);
        assertEquals(4, EnchantmentPreference.protection(method, new Object()));
        assertTrue(EnchantmentPreference.better(true, 4, 60, 2, 70));
        assertFalse(EnchantmentPreference.better(false, 4, 60, 2, 70));
        assertTrue(EnchantmentPreference.better(true, 4, 72, 4, 70));
    }

    @Test
    void toolPreferencesAreOptInAndNeverOverrideTheFastestTier() throws Exception {
        Method method = getClass().getMethod("level", int.class, Object.class);
        AutoToolModule tool = new AutoToolModule();
        Object stack = new Object();
        assertEquals(0, EnchantmentPreference.tool(tool, method, stack));
        tool.setting("prefer_efficiency").setBool(true);
        assertEquals(3, EnchantmentPreference.tool(tool, method, stack));
        tool.setting("prefer_fortune").setBool(true);
        assertEquals(5, EnchantmentPreference.tool(tool, method, stack));
        assertEquals(0, EnchantmentPreference.tool(tool, null, stack));
        assertEquals(0, EnchantmentPreference.tool(tool, method, null));
        tool.setEnabled(true);
        int[] tiers = {600, 600, 500};
        int[] remaining = {99, 40, 100};
        assertEquals(0, tool.bestSlot(tiers, remaining, 0, 600));
        assertEquals(1, tool.bestSlot(tiers, remaining, 0, 600, new int[]{0, 2, 5}));
        tool.setting("durability_threshold").setNumber(50);
        assertEquals(0, tool.bestSlot(tiers, remaining, 0, 600, new int[]{0, 2, 5}));
    }
}
