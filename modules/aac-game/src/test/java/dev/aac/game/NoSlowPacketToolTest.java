package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NoSlowPacketToolTest {
    enum Action {
        START_DESTROY_BLOCK, ABORT_DESTROY_BLOCK, STOP_DESTROY_BLOCK,
        DROP_ALL_ITEMS, DROP_ITEM, RELEASE_USE_ITEM
    }

    enum Facing { DOWN, UP, NORTH, SOUTH, WEST, EAST }

    static final class BlockPos {
        final int x, y, z;
        BlockPos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    }

    static final class ItemStack { }

    static final class C07 {
        final Action action;
        final BlockPos pos;
        final Facing facing;
        C07(Action action, BlockPos pos, Facing facing) {
            this.action = action; this.pos = pos; this.facing = facing;
        }
    }

    static final class C08 {
        final BlockPos pos;
        final int direction;
        final ItemStack stack;
        C08(BlockPos pos, int direction, ItemStack stack, float x, float y, float z) {
            this.pos = pos; this.direction = direction; this.stack = stack;
        }
        int direction() { return direction; }
        ItemStack stack() { return stack; }
    }

    @Test
    void buildsReleaseEmptyAndPlacePacketsAndDetectsUseItem() {
        NoSlowPacketTool tool = new NoSlowPacketTool();
        tool.bind(C07.class, C08.class, ItemStack.class);
        assertTrue(tool.ready());

        Object release = tool.releaseUse();
        assertNotNull(release);
        C07 c07 = (C07) release;
        assertEquals(Action.RELEASE_USE_ITEM, c07.action);
        assertEquals(Facing.DOWN, c07.facing);
        assertEquals(0, c07.pos.x);

        Object empty = tool.emptyUse();
        assertNotNull(empty);
        C08 c08 = (C08) empty;
        assertTrue(tool.isUseItemPlacement(c08));
        assertEquals(255, tool.direction(c08));
        assertEquals(-1, c08.pos.x);

        ItemStack stack = new ItemStack();
        Object placed = tool.place(new BlockPos(3, 4, 5), 1, stack);
        assertNotNull(placed);
        C08 c08p = (C08) placed;
        assertFalse(tool.isUseItemPlacement(c08p));
        assertEquals(1, c08p.direction);
        assertEquals(3, c08p.pos.x);
        assertTrue(tool.stack(c08p) == stack);
    }
}
