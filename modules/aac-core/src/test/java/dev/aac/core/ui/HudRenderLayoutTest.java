package dev.aac.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class HudRenderLayoutTest {
    @Test
    void textLineAddsHorizontalPadding() {
        HudRenderLayout.Slot slot = HudRenderLayout.textLine(12, 24, 100, 15);
        assertEquals(new HudRenderLayout.Slot(12, 24, 108, 15), slot);
        assertEquals(slot.hashCode(), new HudRenderLayout.Slot(12, 24, 108, 15).hashCode());
    }

    @Test
    void centeredTopUsesIntegerCenteredX() {
        assertEquals(new HudRenderLayout.Slot(350, 18, 300, 40),
                HudRenderLayout.centeredTop(1000, 300, 40, 18));
        assertEquals(new HudRenderLayout.Slot(349, 18, 301, 40),
                HudRenderLayout.centeredTop(1000, 301, 40, 18));
    }

    @Test
    void bottomRightAppliesMarginToBothEdges() {
        assertEquals(new HudRenderLayout.Slot(758, 508, 200, 50),
                HudRenderLayout.bottomRight(1000, 600, 200, 50, 42));
    }

    @Test
    void listAboveBottomLeftStacksUpwardWithGap() {
        List<HudRenderLayout.Slot> expected = Arrays.asList(
                new HudRenderLayout.Slot(10, 88, 40, 12),
                new HudRenderLayout.Slot(10, 73, 40, 12),
                new HudRenderLayout.Slot(10, 58, 40, 12));
        assertEquals(expected, HudRenderLayout.listAboveBottomLeft(10, 100, 40, 12, 3, 3));

        List<HudRenderLayout.Slot> negativeGap = Arrays.asList(
                new HudRenderLayout.Slot(10, 88, 40, 12),
                new HudRenderLayout.Slot(10, 78, 40, 12));
        assertEquals(negativeGap, HudRenderLayout.listAboveBottomLeft(10, 100, 40, 12, -2, 2));
    }

    @Test
    void listAboveBottomLeftReturnsEmptyForNonPositiveCount() {
        assertTrue(HudRenderLayout.listAboveBottomLeft(1, 2, 3, 4, 5, 0).isEmpty());
        assertTrue(HudRenderLayout.listAboveBottomLeft(1, 2, 3, 4, 5, -2).isEmpty());
    }
}

