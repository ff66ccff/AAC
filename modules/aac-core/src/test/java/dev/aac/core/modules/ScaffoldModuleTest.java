package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

class ScaffoldModuleTest {
    @Test
    void blockBelowUsesFloorForNegativeCoordinates() {
        assertArrayEquals(new int[] {-2, -3, -4}, ScaffoldModule.blockBelow(-1.2, -2.0, -3.01));
        assertArrayEquals(new int[] {0, -1, -1}, ScaffoldModule.blockBelow(0.99, 0.01, -0.01));
    }

    @Test
    void facingYawPitchPointsFromEyeToBlockCenter() {
        double[] angles = ScaffoldModule.facingYawPitch(0.5, 64.0, 0.0, 0, 63, -2);
        assertTrue(angles[0] >= -180.0 && angles[0] <= 180.0);
        assertTrue(angles[1] >= -90.0 && angles[1] <= 90.0);
        assertEquals(180.0, angles[0], 1.0e-9);

        double eyeY = 65.62;
        double dx = 0.0;
        double dy = 63.5 - eyeY;
        double dz = -1.5;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // CameraMath.lookVector uses the Minecraft convention (yaw 0 looks +Z, pitch down positive).
        double[] look = dev.aac.core.modules.render.CameraMath.lookVector((float) angles[0], (float) angles[1]);
        assertEquals(dx / len, look[0], 1.0e-6);
        assertEquals(dy / len, look[1], 1.0e-6);
        assertEquals(dz / len, look[2], 1.0e-6);
    }

    @Test
    void expandOffsetsHaveExpectedSizeAndContainSquareOffsets() {
        assertArrayEquals(new int[0], ScaffoldModule.expandOffsets(0));
        assertContainsAllOffsets(ScaffoldModule.expandOffsets(1), 1);
        assertContainsAllOffsets(ScaffoldModule.expandOffsets(2), 2);
        assertEquals(18, ScaffoldModule.expandOffsets(1).length);
        assertEquals(50, ScaffoldModule.expandOffsets(2).length);
    }

    @Test
    void shouldPlaceRejectsDisabledOutOfWorldAndZeroChance() {
        FakeGame game = new FakeGame();
        ScaffoldModule module = new ScaffoldModule();
        assertFalse(module.shouldPlace(game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldPlace(game));
        game.inWorld = true;
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldPlace(game));
    }

    @Test
    void shouldPlaceHonorsTickCooldown() {
        FakeGame game = new FakeGame();
        ScaffoldModule module = new ScaffoldModule();
        module.setRngForTests(new Rng(9L));
        module.setting("delay").setNumber(2.0);
        module.setEnabled(true);
        assertTrue(module.shouldPlace(game));
        game.tick();
        assertFalse(module.shouldPlace(game));
        game.tick();
        assertTrue(module.shouldPlace(game));
    }

    @Test
    void settingsUseRequestedDefaultsAndBounds() {
        ScaffoldModule module = new ScaffoldModule();
        assertEquals("NORMAL", module.setting("mode").asModeName());
        assertEquals("STATIC", module.setting("rotation").asModeName());
        assertEquals(0.0, module.setting("expand").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertTrue(module.setting("swing").asBool());
        assertTrue(module.setting("tower").asBool());
        module.setting("chance").setNumber(103.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    private static void assertContainsAllOffsets(int[] offsets, int expand) {
        Set<String> actual = new HashSet<String>();
        for (int i = 0; i < offsets.length; i += 2) {
            actual.add(offsets[i] + ":" + offsets[i + 1]);
        }
        assertEquals((expand * 2 + 1) * (expand * 2 + 1), actual.size());
        for (int dz = -expand; dz <= expand; dz++) {
            for (int dx = -expand; dx <= expand; dx++) {
                assertTrue(actual.contains(dx + ":" + dz));
            }
        }
    }
}
