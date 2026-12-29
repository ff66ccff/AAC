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
    private static final String[] ORDER = {
            "aim_assist", "auto_clicker", "hit_select", "w_tap", "velocity", "no_hit_delay",
            "reach", "right_clicker", "triggerbot", "anti_bot", "anti_fireball",
            "backtrack", "lag_range", "jump_reset",
            "sprint", "strafe", "no_jump_delay", "fake_lag", "bridge_assist", "scaffold",
            "anti_afk", "auto_pearl", "block_in", "timer",
            "fullbright", "tracers", "hitboxes",
            "auto_armor", "auto_tool", "throw_pot", "auto_heal", "auto_totem", "auto_eat",
            "chest_stealer", "refill",
            "chat_spammer", "fast_place", "fastbreak", "time_changer", "weather_changer",
            "auto_respawn", "auto_reconnect"
    };
    private static final int COMBAT = 14;
    private static final int MOVEMENT = 10;
    private static final int RENDER = 3;

    @Test
    void createAllReturnsModulesInStableOrder() {
        List<AacModule> all = Modules.createAll();
        assertEquals(ORDER.length, all.size());
        for (int i = 0; i < ORDER.length; i++) assertEquals(ORDER[i], all.get(i).id());
    }

    @Test
    void idsAreUnique() {
        Set<String> seen = new HashSet<String>();
        for (AacModule m : Modules.createAll()) {
            assertTrue(seen.add(m.id()), "duplicate id " + m.id());
        }
        assertEquals(ORDER.length, seen.size());
    }

    @Test
    void categoriesMatchModuleKinds() {
        List<AacModule> all = Modules.createAll();
        int i = 0;
        for (int k = 0; k < COMBAT; k++, i++) assertEquals(Category.COMBAT, all.get(i).category(), all.get(i).id());
        for (int k = 0; k < MOVEMENT; k++, i++) assertEquals(Category.MOVEMENT, all.get(i).category(), all.get(i).id());
        for (int k = 0; k < RENDER; k++, i++) assertEquals(Category.RENDER, all.get(i).category(), all.get(i).id());
        for (int k = 0; k < 8; k++, i++) assertEquals(Category.INVENTORY, all.get(i).category(), all.get(i).id());
        for (; i < all.size(); i++) assertEquals(Category.WORLD, all.get(i).category(), all.get(i).id());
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
        assertTrue(all.get(7) instanceof RightClickerModule);
        assertTrue(all.get(8) instanceof TriggerBotModule);
        assertTrue(all.get(9) instanceof AntiBotModule);
        assertTrue(all.get(10) instanceof AntiFireballModule);
        assertTrue(all.get(11) instanceof BacktrackModule);
        assertTrue(all.get(12) instanceof LagRangeModule);
        assertTrue(all.get(13) instanceof JumpResetModule);
        assertTrue(all.get(14) instanceof SprintModule);
        assertTrue(all.get(20) instanceof AntiAfkModule);
        assertTrue(all.get(21) instanceof AutoPearlModule);
        assertTrue(all.get(22) instanceof BlockInModule);
        assertTrue(all.get(23) instanceof TimerModule);
        assertTrue(all.get(24) instanceof FullbrightModule);
        assertTrue(all.get(25) instanceof EspTracersModule);
        assertTrue(all.get(26) instanceof HitboxesModule);
        assertTrue(all.get(27) instanceof AutoArmorModule);
        assertTrue(all.get(32) instanceof AutoEatModule);
        assertTrue(all.get(33) instanceof ChestStealerModule);
        assertTrue(all.get(34) instanceof RefillModule);
        assertTrue(all.get(35) instanceof ChatSpammerModule);
        assertTrue(all.get(36) instanceof FastPlaceModule);
        assertTrue(all.get(37) instanceof FastBreakModule);
        assertTrue(all.get(38) instanceof TimeChangerModule);
        assertTrue(all.get(39) instanceof WeatherChangerModule);
        assertTrue(all.get(40) instanceof AutoRespawnModule);
        assertTrue(all.get(41) instanceof AutoReconnectModule);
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
        assertEquals(ORDER.length, registered.size());
        assertEquals(ORDER.length, manager.all().size());
        for (AacModule m : registered) {
            assertSame(m, manager.get(m.id()));
        }
        assertEquals(COMBAT, manager.byCategory(Category.COMBAT).size());
        assertEquals(MOVEMENT, manager.byCategory(Category.MOVEMENT).size());
        assertEquals(RENDER, manager.byCategory(Category.RENDER).size());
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
