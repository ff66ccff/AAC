package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests spawner matching, filtering, settings, modes, and chance rolls. */
final class SpawnerFinderModuleTest {
    @Test
    void exposesIdentityAndDefaults() {
        SpawnerFinderModule module = new SpawnerFinderModule();

        assertEquals("spawner_finder", module.id());
        assertEquals(Category.RENDER, module.category());
        assertArrayEquals(new String[] {"BOX", "TRACER", "BOTH"}, module.setting("mode").modes());
        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(64.0, module.setting("distance").asNumber());
        assertEquals(0xFFFF5555, module.color());
        assertEquals(100.0, module.setting("chance").asNumber());
        assertTrue(module.setting("mob_types").asBool());
    }

    @Test
    void matchesSpawnerIdsCaseInsensitively() {
        SpawnerFinderModule module = enabled(1L);

        assertTrue(module.shouldDraw("minecraft:spawner", 10.0));
        assertTrue(module.shouldDraw("MINECRAFT:MOB_SPAWNER", 10.0));
        assertTrue(module.shouldDraw("custom:Spawner_core", 10.0));
        assertFalse(module.shouldDraw("minecraft:stone", 10.0));
        assertFalse(module.shouldDraw(null, 10.0));
    }

    @Test
    void acceptsOnlyPositiveDistancesWithinTheConfiguredMaximum() {
        SpawnerFinderModule module = enabled(2L);

        assertFalse(module.shouldDraw("spawner", 0.0));
        assertFalse(module.shouldDraw("spawner", -1.0));
        assertFalse(module.shouldDraw("spawner", Double.NaN));
        assertTrue(module.shouldDraw("spawner", 0.01));
        assertTrue(module.shouldDraw("spawner", 64.0));
        assertFalse(module.shouldDraw("spawner", Math.nextUp(64.0)));

        Setting distance = module.setting("distance");
        distance.setNumber(8.0);
        assertTrue(module.shouldDraw("spawner", 8.0));
        assertFalse(module.shouldDraw("spawner", 8.1));
        distance.setNumber(256.0);
        assertTrue(module.shouldDraw("spawner", 256.0));
        assertFalse(module.shouldDraw("spawner", Math.nextUp(256.0)));
    }

    @Test
    void disabledModuleNeverDraws() {
        SpawnerFinderModule module = new SpawnerFinderModule();

        assertFalse(module.shouldDraw("spawner", 10.0));
    }

    @Test
    void selectsBoxAndTracerModes() {
        SpawnerFinderModule module = new SpawnerFinderModule();
        Setting mode = module.setting("mode");

        mode.setMode("BOX");
        assertTrue(module.drawBox());
        assertFalse(module.drawTracer());

        mode.setMode("TRACER");
        assertFalse(module.drawBox());
        assertTrue(module.drawTracer());

        mode.setMode("BOTH");
        assertTrue(module.drawBox());
        assertTrue(module.drawTracer());
    }

    @Test
    void respectsZeroAndFullChance() {
        SpawnerFinderModule module = enabled(3L);

        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldDraw("spawner", 10.0));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldDraw("spawner", 10.0));
    }

    @Test
    void rollsConfiguredChanceWithInjectedRng() {
        SpawnerFinderModule module = new SpawnerFinderModule();
        Rng actual = new Rng(77L);
        Rng expected = new Rng(77L);
        module.setRngForTests(actual);
        module.setEnabled(true);
        module.setting("chance").setNumber(36.0);

        assertEquals(35.0, module.setting("chance").asNumber());
        assertFalse(module.shouldDraw("stone", 10.0));
        assertEquals(expected.chance(0.35), module.shouldDraw("spawner", 10.0));
        assertEquals(expected.chance(0.35), module.shouldDraw("SPAWNER", 10.0));
    }

    private static SpawnerFinderModule enabled(long seed) {
        SpawnerFinderModule module = new SpawnerFinderModule();
        module.setRngForTests(new Rng(seed));
        module.setEnabled(true);
        return module;
    }
}
