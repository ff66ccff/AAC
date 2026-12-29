package dev.aac.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests HUD position snapping and screen bounds. */
class HudSnapModelTest {
    @Test
    void snapUsesInclusiveThresholdAndLeavesDistantValuesAlone() {
        assertEquals(20, HudSnapModel.snap(14, 20, 6));
        assertEquals(20, HudSnapModel.snap(26, 20, 6));
        assertEquals(13, HudSnapModel.snap(13, 20, 6));
    }

    @Test
    void zeroAndNegativeThresholdOnlySnapExactMatches() {
        assertEquals(10, HudSnapModel.snap(10, 10, 0));
        assertEquals(11, HudSnapModel.snap(11, 10, 0));
        assertEquals(11, HudSnapModel.snap(11, 10, -5));
    }

    @Test
    void snapXHandlesBothEdgesAndCenter() {
        assertArrayEquals(new int[] { 0 }, HudSnapModel.snapX(5, 40, 200, 6));
        assertArrayEquals(new int[] { 160 }, HudSnapModel.snapX(155, 40, 200, 6));
        assertArrayEquals(new int[] { 80 }, HudSnapModel.snapX(85, 40, 200, 6));
    }

    @Test
    void snapYHandlesBothEdgesAndCenter() {
        assertArrayEquals(new int[] { 0 }, HudSnapModel.snapY(5, 40, 200, 6));
        assertArrayEquals(new int[] { 160 }, HudSnapModel.snapY(155, 40, 200, 6));
        assertArrayEquals(new int[] { 80 }, HudSnapModel.snapY(85, 40, 200, 6));
    }

    @Test
    void positionClampsBeforeSnappingEachAxis() {
        assertArrayEquals(new int[] { 0, 160 },
                HudSnapModel.position(-20, 300, 40, 40, 200, 200, 6));
        assertArrayEquals(new int[] { 80, 80 },
                HudSnapModel.position(85, 85, 40, 40, 200, 200, 6));
        assertArrayEquals(new int[] { 0, 0 },
                HudSnapModel.position(500, 500, 240, 240, 200, 200, 0));
    }

    @Test
    void oversizedElementDoesNotSnapBackOutsideScreen() {
        assertArrayEquals(new int[] { 0 }, HudSnapModel.snapX(0, 240, 200, 100));
        assertArrayEquals(new int[] { 0 }, HudSnapModel.snapY(0, 240, 200, 100));
        assertArrayEquals(new int[] { 0, 0 },
                HudSnapModel.position(0, 0, 240, 240, 200, 200, 100));
    }
}
