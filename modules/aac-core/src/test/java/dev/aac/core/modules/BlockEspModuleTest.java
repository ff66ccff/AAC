package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests block ESP settings, drawing modes, and candidate filtering. */
final class BlockEspModuleTest {
    private final BlockEspModule module = new BlockEspModule();

    @Test
    void exposesIdentityAndDefaults() {
        assertEquals("block_esp", module.id());
        assertEquals(Category.RENDER, module.category());
        assertArrayEquals(new String[] {"OUTLINE", "FILL", "BOTH"}, module.setting("mode").modes());
        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(0xFF00FF88, module.color());
        assertEquals(64, module.maxBlocks());
        assertEquals(48.0, module.setting("distance").asNumber());
        assertEquals(100.0, module.setting("chance").asNumber());
    }

    @Test
    void drawsOnlyWhileEnabled() {
        assertFalse(module.shouldDraw(1.0));
        module.setEnabled(true);
        assertTrue(module.shouldDraw(1.0));
        module.setEnabled(false);
        assertFalse(module.shouldDraw(1.0));
    }

    @Test
    void acceptsPositiveDistancesThroughTheConfiguredMaximum() {
        module.setEnabled(true);
        assertFalse(module.shouldDraw(-1.0));
        assertFalse(module.shouldDraw(0.0));
        assertFalse(module.shouldDraw(Double.NaN));
        assertTrue(module.shouldDraw(0.01));
        assertTrue(module.shouldDraw(48.0));
        assertFalse(module.shouldDraw(Math.nextUp(48.0)));

        Setting distance = module.setting("distance");
        distance.setNumber(0.0);
        assertTrue(module.shouldDraw(8.0));
        assertFalse(module.shouldDraw(8.1));
        distance.setNumber(55.0);
        assertTrue(module.shouldDraw(56.0));
        assertFalse(module.shouldDraw(56.1));
        distance.setNumber(256.0);
        assertTrue(module.shouldDraw(128.0));
        assertFalse(module.shouldDraw(128.1));
    }

    @Test
    void selectsOutlineAndFillIndependently() {
        Setting mode = module.setting("mode");
        mode.setMode("OUTLINE");
        assertTrue(module.drawOutline());
        assertFalse(module.drawFill());

        mode.setMode("FILL");
        assertFalse(module.drawOutline());
        assertTrue(module.drawFill());

        mode.setMode("BOTH");
        assertTrue(module.drawOutline());
        assertTrue(module.drawFill());
    }

    @Test
    void readsUpdatedColorAndClampedBlockLimit() {
        module.setting("color").setColor(0x80123456);
        assertEquals(0x80123456, module.color());

        Setting limit = module.setting("limit");
        limit.setNumber(0);
        assertEquals(1, module.maxBlocks());
        limit.setNumber(73);
        assertEquals(73, module.maxBlocks());
        limit.setNumber(513);
        assertEquals(512, module.maxBlocks());
    }

    @Test
    void respectsZeroAndFullChance() {
        module.setEnabled(true);
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldDraw(10.0));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldDraw(10.0));
    }

    @Test
    void rollsSeededChanceOnlyForEligibleBlocks() {
        module.setRngForTests(new Rng(77L));
        Rng expected = new Rng(77L);
        module.setting("chance").setNumber(36.0);
        assertEquals(35.0, module.setting("chance").asNumber());

        assertFalse(module.shouldDraw(10.0));
        module.setEnabled(true);
        assertFalse(module.shouldDraw(49.0));
        for (int i = 0; i < 20; i++) {
            assertEquals(expected.chance(0.35), module.shouldDraw(10.0));
        }
    }
}
