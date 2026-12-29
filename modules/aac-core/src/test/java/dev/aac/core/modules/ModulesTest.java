package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ModulesTest {
    /** Registration order with category, kept in sync with Modules.createAll(). */
    private static final String[][] SPEC = {
            {"aim_assist", "COMBAT"}, {"auto_clicker", "COMBAT"}, {"hit_select", "COMBAT"}, {"w_tap", "COMBAT"}, {"velocity", "COMBAT"}, {"no_hit_delay", "COMBAT"}, {"reach", "COMBAT"}, {"right_clicker", "COMBAT"}, {"triggerbot", "COMBAT"}, {"anti_bot", "COMBAT"}, {"anti_fireball", "COMBAT"}, {"backtrack", "COMBAT"},
            {"lag_range", "COMBAT"}, {"jump_reset", "COMBAT"}, {"auto_block", "COMBAT"}, {"sprint_reset", "COMBAT"}, {"auto_weapon", "COMBAT"}, {"silent_aura", "COMBAT"}, {"sprint", "MOVEMENT"}, {"strafe", "MOVEMENT"}, {"no_jump_delay", "MOVEMENT"}, {"fake_lag", "MOVEMENT"}, {"bridge_assist", "MOVEMENT"}, {"scaffold", "MOVEMENT"},
            {"anti_afk", "MOVEMENT"}, {"auto_pearl", "MOVEMENT"}, {"block_in", "MOVEMENT"}, {"timer", "MOVEMENT"}, {"no_slow", "MOVEMENT"}, {"anti_void", "MOVEMENT"}, {"no_fall", "MOVEMENT"}, {"safe_walk", "MOVEMENT"}, {"blink", "MOVEMENT"}, {"mlg", "MOVEMENT"}, {"fullbright", "RENDER"}, {"tracers", "RENDER"},
            {"hitboxes", "RENDER"}, {"pitch_lock", "RENDER"}, {"chams", "RENDER"}, {"xray", "RENDER"}, {"storage_esp", "RENDER"}, {"item_esp", "RENDER"}, {"bed_plates", "RENDER"}, {"trajectories", "RENDER"}, {"freelook", "RENDER"}, {"nametags", "RENDER"}, {"clear_water", "RENDER"}, {"block_overlay", "RENDER"},
            {"hit_color", "RENDER"}, {"inventory_blur", "RENDER"}, {"player_esp", "RENDER"}, {"block_esp", "RENDER"}, {"cape", "RENDER"}, {"search", "RENDER"}, {"anti_debuff", "RENDER"}, {"freecam", "RENDER"}, {"projectiles", "RENDER"}, {"spawner_finder", "RENDER"}, {"rearview", "RENDER"}, {"auto_armor", "INVENTORY"},
            {"auto_tool", "INVENTORY"}, {"throw_pot", "INVENTORY"}, {"auto_heal", "INVENTORY"}, {"auto_totem", "INVENTORY"}, {"auto_eat", "INVENTORY"}, {"chest_stealer", "INVENTORY"}, {"refill", "INVENTORY"}, {"auto_gap", "INVENTORY"}, {"inventory_cleaner", "INVENTORY"}, {"armor_switch", "INVENTORY"}, {"throw_debuff", "INVENTORY"}, {"auto_item", "INVENTORY"},
            {"inventory_manager", "INVENTORY"}, {"chat_spammer", "WORLD"}, {"fast_place", "WORLD"}, {"fastbreak", "WORLD"}, {"time_changer", "WORLD"}, {"weather_changer", "WORLD"}, {"auto_respawn", "WORLD"}, {"auto_reconnect", "WORLD"}, {"panic", "WORLD"}, {"target_indicator", "HUD"}, {"potion_status", "HUD"}, {"armor_status", "HUD"},
            {"text_gui", "HUD"}, {"radar", "HUD"}, {"compass", "HUD"}, {"keystrokes", "HUD"}, {"clock", "HUD"}, {"coords_fps", "HUD"}, {"reach_display", "HUD"}, {"watermark", "HUD"}, {"scoreboard", "HUD"}, {"chat_filter", "HUD"}, {"name_protect", "HUD"}, {"friends", "HUD"},
            {"macros", "HUD"}, {"duel_info", "HUD"}, {"no_click_delay", "HUD"}
    };

    private static Map<String, AacModule> byId(List<AacModule> all) {
        Map<String, AacModule> map = new HashMap<String, AacModule>();
        for (AacModule m : all) map.put(m.id(), m);
        return map;
    }

    @Test
    void createAllReturnsModulesInStableOrder() {
        List<AacModule> all = Modules.createAll();
        assertEquals(SPEC.length, all.size());
        for (int i = 0; i < SPEC.length; i++) {
            assertEquals(SPEC[i][0], all.get(i).id(), "index " + i);
        }
    }

    @Test
    void idsAreUnique() {
        Set<String> seen = new HashSet<String>();
        for (AacModule m : Modules.createAll()) {
            assertTrue(seen.add(m.id()), "duplicate id " + m.id());
        }
        assertEquals(SPEC.length, seen.size());
    }

    @Test
    void categoriesMatchModuleKinds() {
        List<AacModule> all = Modules.createAll();
        for (int i = 0; i < SPEC.length; i++) {
            assertEquals(Category.valueOf(SPEC[i][1]), all.get(i).category(), all.get(i).id());
        }
    }

    @Test
    void concreteModuleTypesAndTranslationKeys() {
        Map<String, AacModule> m = byId(Modules.createAll());
        assertTrue(m.get("aim_assist") instanceof AimAssistModule);
        assertTrue(m.get("auto_clicker") instanceof AutoClickerModule);
        assertTrue(m.get("hit_select") instanceof HitSelectModule);
        assertTrue(m.get("w_tap") instanceof WTapModule);
        assertTrue(m.get("velocity") instanceof VelocityModule);
        assertTrue(m.get("no_hit_delay") instanceof NoHitDelayModule);
        assertTrue(m.get("reach") instanceof ReachModule);
        assertTrue(m.get("backtrack") instanceof BacktrackModule);
        assertTrue(m.get("lag_range") instanceof LagRangeModule);
        assertTrue(m.get("jump_reset") instanceof JumpResetModule);
        assertTrue(m.get("auto_block") instanceof AutoBlockModule);
        assertTrue(m.get("sprint_reset") instanceof SprintResetModule);
        assertTrue(m.get("auto_weapon") instanceof AutoWeaponModule);
        assertTrue(m.get("silent_aura") instanceof SilentAuraModule);
        assertTrue(m.get("sprint") instanceof SprintModule);
        assertTrue(m.get("no_slow") instanceof NoSlowModule);
        assertTrue(m.get("anti_void") instanceof AntiVoidModule);
        assertTrue(m.get("no_fall") instanceof NoFallModule);
        assertTrue(m.get("safe_walk") instanceof SafeWalkModule);
        assertTrue(m.get("blink") instanceof BlinkModule);
        assertTrue(m.get("mlg") instanceof MLGModule);
        assertTrue(m.get("freecam") instanceof FreeCamModule);
        assertTrue(m.get("projectiles") instanceof ProjectilesModule);
        assertTrue(m.get("spawner_finder") instanceof SpawnerFinderModule);
        assertTrue(m.get("armor_switch") instanceof ArmorSwitchModule);
        assertTrue(m.get("panic") instanceof PanicModule);
        assertTrue(m.get("pitch_lock") instanceof PitchLockModule);
        assertTrue(m.get("chams") instanceof ChamsModule);
        assertTrue(m.get("nametags") instanceof NametagsModule);
        assertTrue(m.get("player_esp") instanceof PlayerEspModule);
        assertTrue(m.get("block_esp") instanceof BlockEspModule);
        assertTrue(m.get("cape") instanceof CapeModule);
        assertTrue(m.get("search") instanceof SearchModule);
        assertTrue(m.get("auto_armor") instanceof AutoArmorModule);
        assertTrue(m.get("auto_gap") instanceof AutoGapModule);
        assertTrue(m.get("inventory_cleaner") instanceof InventoryCleanerModule);
        assertTrue(m.get("chat_spammer") instanceof ChatSpammerModule);
        assertTrue(m.get("auto_reconnect") instanceof AutoReconnectModule);
        assertTrue(m.get("target_indicator") instanceof TargetIndicatorModule);
        assertTrue(m.get("radar") instanceof RadarModule);
        assertTrue(m.get("compass") instanceof CompassModule);
        assertTrue(m.get("keystrokes") instanceof KeystrokesModule);
        assertTrue(m.get("clock") instanceof ClockModule);
        assertTrue(m.get("coords_fps") instanceof CoordsFpsModule);
        assertTrue(m.get("reach_display") instanceof ReachDisplayModule);
        assertTrue(m.get("watermark") instanceof WatermarkModule);
        assertTrue(m.get("scoreboard") instanceof ScoreboardModule);
        assertTrue(m.get("rearview") instanceof RearviewModule);
        assertTrue(m.get("throw_debuff") instanceof ThrowDebuffModule);
        assertTrue(m.get("chat_filter") instanceof ChatFilterModule);
        assertTrue(m.get("name_protect") instanceof NameProtectModule);
        assertTrue(m.get("friends") instanceof FriendsModule);
        assertTrue(m.get("macros") instanceof MacrosModule);
        assertTrue(m.get("duel_info") instanceof DuelInfoModule);
        assertTrue(m.get("no_click_delay") instanceof NoClickDelayModule);
        assertTrue(m.get("auto_item") instanceof AutoItemModule);
        assertTrue(m.get("inventory_manager") instanceof InventoryManagerModule);
        for (AacModule mod : m.values()) {
            assertEquals("module." + mod.id() + ".name", mod.nameKey());
            assertEquals("module." + mod.id() + ".desc", mod.descKey());
            assertTrue(!mod.settings().isEmpty());
        }
    }

    @Test
    void registerAddsAllModulesToManager() {
        ModuleManager manager = new ModuleManager();
        List<AacModule> registered = Modules.register(manager);
        List<String> ids = Modules.ids();
        List<AacModule> created = Modules.createAll();
        assertEquals(created.size(), registered.size());
        assertEquals(ids.size(), manager.all().size());
        for (int i = 0; i < ids.size(); i++) {
            assertEquals(ids.get(i), registered.get(i).id());
            assertEquals(ids.get(i), manager.all().get(i).id());
            assertNotNull(manager.get(ids.get(i)), ids.get(i));
            assertEquals(ids.get(i), manager.get(ids.get(i)).id());
        }
        Map<String, Integer> counts = new HashMap<String, Integer>();
        for (String[] row : SPEC) {
            Integer n = counts.get(row[1]);
            counts.put(row[1], Integer.valueOf(n == null ? 1 : n.intValue() + 1));
        }
        for (String cat : counts.keySet()) {
            assertEquals(counts.get(cat).intValue(),
                    manager.byCategory(Category.valueOf(cat)).size(), cat);
        }
    }
    @Test
    void registerRejectsNullManager() {
        assertThrows(IllegalArgumentException.class, () -> Modules.register(null));
    }

    @Test
    void moduleListsAreUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () -> Modules.ids().add("extra"));
        assertThrows(UnsupportedOperationException.class, () -> Modules.createAll().add(null));
    }

    @Test
    void registeringTwiceUsesIndependentManagersAndModules() {
        ModuleManager firstManager = new ModuleManager();
        ModuleManager secondManager = new ModuleManager();
        List<AacModule> first = Modules.register(firstManager);
        List<AacModule> second = Modules.register(secondManager);
        assertEquals(Modules.ids().size(), firstManager.all().size());
        assertEquals(Modules.ids().size(), secondManager.all().size());
        for (int i = 0; i < Modules.ids().size(); i++) {
            assertTrue(first.get(i) != second.get(i));
        }

        String removedId = Modules.ids().get(0);
        assertSame(first.get(0), firstManager.unregister(removedId));
        assertEquals(Modules.ids().size() - 1, firstManager.all().size());
        assertSame(second.get(0), secondManager.get(removedId));
        assertEquals(Modules.ids().size(), secondManager.all().size());
    }

    @Test
    void createAllReturnsFreshInstances() {
        List<AacModule> first = Modules.createAll();
        List<AacModule> second = Modules.createAll();
        for (int i = 0; i < first.size(); i++) {
            assertNotNull(first.get(i));
            assertTrue(first.get(i) != second.get(i));
            assertEquals(first.get(i).id(), second.get(i).id());
        }
    }

    @Test
    void idsListMatchesCreateAll() {
        List<AacModule> all = Modules.createAll();
        List<String> ids = Modules.ids();
        assertEquals(all.size(), ids.size());
        for (int i = 0; i < all.size(); i++) {
            assertEquals(all.get(i).id(), ids.get(i));
        }
    }

    @Test
    void settingIdsAvoidDuplicatesWithinEveryModule() {
        for (AacModule m : Modules.createAll()) {
            Set<String> ids = new HashSet<String>();
            for (int i = 0; i < m.settings().size(); i++) {
                String id = m.settings().get(i).id();
                assertTrue(ids.add(id), "duplicate setting " + id + " in " + m.id());
            }
            assertEquals(m.settings().size(), m.settingsById().size());
        }
    }
}
