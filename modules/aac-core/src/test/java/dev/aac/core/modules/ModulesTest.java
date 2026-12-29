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
    @Test
    void createAllReturnsSixModulesInCombatThenMovementOrder() {
        List<AacModule> all = Modules.createAll();
        assertEquals(6, all.size());
        assertEquals("aim_assist", all.get(0).id());
        assertEquals("auto_clicker", all.get(1).id());
        assertEquals("hit_select", all.get(2).id());
        assertEquals("w_tap", all.get(3).id());
        assertEquals("sprint", all.get(4).id());
        assertEquals("strafe", all.get(5).id());
    }

    @Test
    void idsAreUnique() {
        Set<String> seen = new HashSet<String>();
        for (AacModule m : Modules.createAll()) {
            assertTrue(seen.add(m.id()), "duplicate id " + m.id());
        }
        assertEquals(6, seen.size());
    }

    @Test
    void categoriesMatchModuleKinds() {
        List<AacModule> all = Modules.createAll();
        assertEquals(Category.COMBAT, all.get(0).category());
        assertEquals(Category.COMBAT, all.get(1).category());
        assertEquals(Category.COMBAT, all.get(2).category());
        assertEquals(Category.COMBAT, all.get(3).category());
        assertEquals(Category.MOVEMENT, all.get(4).category());
        assertEquals(Category.MOVEMENT, all.get(5).category());
    }

    @Test
    void concreteModuleTypesAndTranslationKeys() {
        List<AacModule> all = Modules.createAll();
        assertTrue(all.get(0) instanceof AimAssistModule);
        assertTrue(all.get(1) instanceof AutoClickerModule);
        assertTrue(all.get(2) instanceof HitSelectModule);
        assertTrue(all.get(3) instanceof WTapModule);
        assertTrue(all.get(4) instanceof SprintModule);
        assertTrue(all.get(5) instanceof StrafeModule);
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
        assertEquals(6, registered.size());
        assertEquals(6, manager.all().size());
        for (AacModule m : registered) {
            assertSame(m, manager.get(m.id()));
        }
        assertEquals(4, manager.byCategory(Category.COMBAT).size());
        assertEquals(2, manager.byCategory(Category.MOVEMENT).size());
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
