package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class BlockEspModelTest {
    private static final float[] IDENTITY = new float[] {
            1.0F, 0.0F, 0.0F, 0.0F,
            0.0F, 1.0F, 0.0F, 0.0F,
            0.0F, 0.0F, 1.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F
    };
    private static final float[] ORTHOGRAPHIC = new float[] {
            0.5F, 0.0F, 0.0F, 0.0F,
            0.0F, 0.5F, 0.0F, 0.0F,
            0.0F, 0.0F, -1.0F, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F
    };

    @Test
    void blockEqualityIncludesCoordinatesNameAndDistance() {
        BlockEspModel.Block first = new BlockEspModel.Block(1, 2, 3, "ore", 4.0D);
        BlockEspModel.Block same = new BlockEspModel.Block(1, 2, 3, "ore", 4.0D);
        BlockEspModel.Block different = new BlockEspModel.Block(1, 2, 3, "ore", 5.0D);

        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        assertFalse(first.equals(different));
    }

    @Test
    void nearestSortsByBlockCenterDistance() {
        BlockEspModel.Block far = new BlockEspModel.Block(3, 0, 0, "far", 99.0D);
        BlockEspModel.Block near = new BlockEspModel.Block(1, 1, 0, "near", 99.0D);

        BlockEspModel.Block result = BlockEspModel.nearest(0, 0, 0,
                Arrays.asList(far, near), Math.sqrt(2.0D));

        assertEquals(near, result);
    }

    @Test
    void nearestRejectsNullEmptyAndOutOfRangeCandidates() {
        BlockEspModel.Block candidate = new BlockEspModel.Block(2, 0, 0, "stone", 0.0D);

        assertNull(BlockEspModel.nearest(0, 0, 0, null, 10.0D));
        assertNull(BlockEspModel.nearest(0, 0, 0, Arrays.<BlockEspModel.Block>asList(), 10.0D));
        assertNull(BlockEspModel.nearest(0, 0, 0,
                Arrays.asList((BlockEspModel.Block) null, candidate), 1.0D));
    }

    @Test
    void projectBlockProjectsOneByOneUnitCube() {
        EspModel.ScreenRect rect = BlockEspModel.projectBlock(0, 0, -3,
                IDENTITY, ORTHOGRAPHIC, 800, 600);

        assertTrue(rect.valid);
        assertEquals(400.0F, rect.x, 0.001F);
        assertEquals(150.0F, rect.y, 0.001F);
        assertEquals(200.0F, rect.width, 0.001F);
        assertEquals(150.0F, rect.height, 0.001F);
    }

    @Test
    void visibilityAcceptsPartialAndFullIntersectionAndRejectsOffscreen() {
        assertTrue(BlockEspModel.isVisible(new EspModel.ScreenRect(-10.0F, 10.0F,
                20.0F, 20.0F, true), 100, 100));
        assertTrue(BlockEspModel.isVisible(new EspModel.ScreenRect(10.0F, 10.0F,
                20.0F, 20.0F, true), 100, 100));
        assertFalse(BlockEspModel.isVisible(new EspModel.ScreenRect(-30.0F, 10.0F,
                20.0F, 20.0F, true), 100, 100));
        assertFalse(BlockEspModel.isVisible(new EspModel.ScreenRect(10.0F, 10.0F,
                20.0F, 20.0F, false), 100, 100));
    }

    @Test
    void colorForBlockUsesNearAndFarEndpoints() {
        int near = 0xFF00FF00;
        int far = 0xFFFF0000;

        assertEquals(near, BlockEspModel.colorForBlock(0.0D, near, far, 10.0D));
        assertEquals(far, BlockEspModel.colorForBlock(10.0D, near, far, 10.0D));
    }
}
