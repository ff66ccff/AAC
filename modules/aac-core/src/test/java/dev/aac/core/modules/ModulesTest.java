package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

class ModulesTest {
    /** Registration order with category, kept in sync with Modules.createAll(). */
    private static final String[][] SPEC = {
            {"aim_assist", "COMBAT"}, {"auto_clicker", "COMBAT"}, {"hit_select", "COMBAT"},
            {"w_tap", "COMBAT"}, {"velocity", "COMBAT"}, {"no_hit_delay", "COMBAT"},
            {"reach", "COMBAT"}, {"right_clicker", "COMBAT"}, {"triggerbot", "COMBAT"},
            {"anti_bot", "COMBAT"}, {"anti_fireball", "COMBAT"}, {"backtrack", "COMBAT"},
            {"lag_range", "COMBAT"}, {"jump_reset", "COMBAT"}, {"auto_block", "COMBAT"},
            {"sprint_reset", "COMBAT"}, {"auto_weapon", "COMBAT"},
            {"sprint", "MOVEMENT"}, {"strafe", "MOVEMENT"}, {"no_jump_delay", "MOVEMENT"},
            {"fake_lag", "MOVEMENT"}, {"bridge_assist", "MOVEMENT"}, {"scaffold", "MOVEMENT"},
            {"anti_afk", "MOVEMENT"}, {"auto_pearl", "MOVEMENT"}, {"block_in", "MOVEMENT"},
            {"timer", "MOVEMENT"}, {"no_slow", "MOVEMENT"}, {"anti_void", "MOVEMENT"},
            {"no_fall", "MOVEMENT"},
            {"fullbright", "RENDER"}, {"tracers", "RENDER"}, {"hitboxes", "RENDER"},
            {"pitch_lock", "RENDER"},
            {"chams", "RENDER"}, {"xray", "RENDER"}, {"storage_esp", "RENDER"},
            {"item_esp", "RENDER"}, {"bed_plates", "RENDER"}, {"trajectories", "RENDER"},
            {"freelook", "RENDER"}, {"nametags", "RENDER"}, {"clear_water", "RENDER"},
            {"block_overlay", "RENDER"}, {"hit_color", "RENDER"}, {"inventory_blur", "RENDER"},
            {"auto_armor", "INVENTORY"}, {"auto_tool", "INVENTORY"}, {"throw_pot", "INVENTORY"},
            {"auto_heal", "INVENTORY"}, {"auto_totem", "INVENTORY"}, {"auto_eat", "INVENTORY"},
            {"chest_stealer", "INVENTORY"}, {"refill", "INVENTORY"}, {"auto_gap", "INVENTORY"},
            {"chat_spammer", "WORLD"}, {"fast_place", "WORLD"}, {"fastbreak", "WORLD"},
            {"time_changer", "WORLD"}, {"weather_changer", "WORLD"}, {"auto_respawn", "WORLD"},
            {"auto_reconnect", "WORLD"},
            {"target_indicator", "HUD"}, {"potion_status", "HUD"}, {"armor_status", "HUD"},
            {"text_gui", "HUD"}, {"radar", "HUD"}
    };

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
        List<AacModule> all = Modules.createAll();
        assertTrue(all.get(0) instanceof AimAssistModule);
        assertTrue(all.get(1) instanceof AutoClickerModule);
        assertTrue(all.get(2) instanceof HitSelectModule);
        assertTrue(all.get(3) instanceof WTapModule);
        assertTrue(all.get(4) instanceof VelocityModule);
        assertTrue(all.get(5) instanceof NoHitDelayModule);
        assertTrue(all.get(6) instanceof ReachModule);
        assertTrue(all.get(11) instanceof BacktrackModule);
        assertTrue(all.get(12) instanceof LagRangeModule);
        assertTrue(all.get(13) instanceof JumpResetModule);
        assertTrue(all.get(14) instanceof AutoBlockModule);
        assertTrue(all.get(15) instanceof SprintResetModule);
        assertTrue(all.get(16) instanceof AutoWeaponModule);
        assertTrue(all.get(17) instanceof SprintModule);
        assertTrue(all.get(27) instanceof NoSlowModule);
        assertTrue(all.get(28) instanceof AntiVoidModule);
        assertTrue(all.get(29) instanceof NoFallModule);
        assertTrue(all.get(33) instanceof PitchLockModule);
        assertTrue(all.get(34) instanceof ChamsModule);
        assertTrue(all.get(41) instanceof NametagsModule);
        assertTrue(all.get(46) instanceof AutoArmorModule);
        assertTrue(all.get(55) instanceof ChatSpammerModule);
        assertTrue(all.get(61) instanceof AutoReconnectModule);
        assertTrue(all.get(62) instanceof TargetIndicatorModule);
        assertTrue(all.get(66) instanceof RadarModule);
        for (AacModule m : all) {
            assertEquals("module." + m.id() + ".name", m.nameKey());
            assertEquals("module." + m.id() + ".desc", m.descKey());
            assertTrue(!m.settings().isEmpty());
        }
    }

    @Test
    void registerAddsAllModulesToManager() {
        ModuleManager manager = new ModuleManager();
        List<AacModule> registered = Modules.register(manager);
        assertEquals(SPEC.length, registered.size());
        assertEquals(SPEC.length, manager.all().size());
        for (AacModule m : registered) {
            assertSame(m, manager.get(m.id()));
        }
        int combat = 0, movement = 0, render = 0, inventory = 0, world = 0, hud = 0;
        for (int i = 0; i < SPEC.length; i++) {
            switch (SPEC[i][1]) {
                case "COMBAT": combat++; break;
                case "MOVEMENT": movement++; break;
                case "RENDER": render++; break;
                case "INVENTORY": inventory++; break;
                case "WORLD": world++; break;
                default: hud++; break;
            }
        }
        assertEquals(combat, manager.byCategory(Category.COMBAT).size());
        assertEquals(movement, manager.byCategory(Category.MOVEMENT).size());
        assertEquals(render, manager.byCategory(Category.RENDER).size());
        assertEquals(inventory, manager.byCategory(Category.INVENTORY).size());
        assertEquals(world, manager.byCategory(Category.WORLD).size());
        assertEquals(hud, manager.byCategory(Category.HUD).size());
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
