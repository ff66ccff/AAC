package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class BlockInModuleTest {
    @Test
    void offsetsReturnTheRequestedPrefixInFixedOrder() {
        assertArrayEquals(new int[] {1, 0, -1, 0}, BlockInModule.offsetOffsets(1));
        assertArrayEquals(new int[] {1, 0, -1, 0, 0, 1, 0, -1}, BlockInModule.offsetOffsets(2));
        assertArrayEquals(new int[] {1, 0, -1, 0, 0, 1, 0, -1, 1, 1, 1, -1},
                BlockInModule.offsetOffsets(3));
        assertArrayEquals(new int[] {1, 0, -1, 0, 0, 1, 0, -1, 1, 1, 1, -1, -1, 1, -1, -1},
                BlockInModule.offsetOffsets(4));
    }

    @Test
    void offsetsHandleValuesOutsideTheSettingRange() {
        assertArrayEquals(new int[0], BlockInModule.offsetOffsets(0));
        assertArrayEquals(BlockInModule.offsetOffsets(4), BlockInModule.offsetOffsets(5));
    }

    @Test
    void identityAndSettingsMatchTheContract() {
        BlockInModule module = new BlockInModule();
        assertEquals("block_in", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertEquals("SURROUND", module.setting("mode").asModeName());
        assertArrayEquals(new String[] {"SURROUND", "OP"}, module.setting("mode").modes());
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(2.0, module.setting("blocks").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        module.setting("blocks").setNumber(0.0);
        assertEquals(1.0, module.setting("blocks").asNumber(), 0.0);
        module.setting("blocks").setNumber(5.0);
        assertEquals(4.0, module.setting("blocks").asNumber(), 0.0);
        module.setting("chance").setNumber(103.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    @Test
    void shouldPlaceRejectsDisabledOutOfWorldAndZeroChance() {
        FakeGame game = new FakeGame();
        BlockInModule module = new BlockInModule();
        assertFalse(module.shouldPlace(game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldPlace(game));
        game.inWorld = true;
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldPlace(game));
    }

    @Test
    void shouldPlaceHonorsChanceAndTickCooldown() {
        FakeGame game = new FakeGame();
        BlockInModule module = new BlockInModule();
        module.setRngForTests(new Rng(1L));
        module.setting("delay").setNumber(2.0);
        module.setEnabled(true);
        assertTrue(module.shouldPlace(game));
        assertFalse(module.shouldPlace(game));
        game.tick();
        assertFalse(module.shouldPlace(game));
        game.tick();
        assertTrue(module.shouldPlace(game));

        module.setting("chance").setNumber(0.0);
        game.tick();
        game.tick();
        assertFalse(module.shouldPlace(game));
    }

    @Test
    void disableAndWorldLeaveClearTheCooldown() {
        FakeGame game = new FakeGame();
        BlockInModule module = new BlockInModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(5.0);
        assertTrue(module.shouldPlace(game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldPlace(game));
        module.onWorldLeave(game);
        assertTrue(module.shouldPlace(game));
    }
}
