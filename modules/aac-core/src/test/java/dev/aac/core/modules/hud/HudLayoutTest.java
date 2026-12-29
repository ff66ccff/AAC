package dev.aac.core.modules.hud;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudLayoutTest {
    @Test
    void placesEveryAnchor() {
        assertEquals(new HudLayout.Box(3, 4, 20, 10),
                HudLayout.place(HudLayout.Anchor.TOP_LEFT, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(40, 4, 20, 10),
                HudLayout.place(HudLayout.Anchor.TOP_CENTER, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(77, 4, 20, 10),
                HudLayout.place(HudLayout.Anchor.TOP_RIGHT, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(3, 39, 20, 10),
                HudLayout.place(HudLayout.Anchor.MIDDLE_LEFT, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(77, 39, 20, 10),
                HudLayout.place(HudLayout.Anchor.MIDDLE_RIGHT, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(3, 66, 20, 10),
                HudLayout.place(HudLayout.Anchor.BOTTOM_LEFT, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(40, 66, 20, 10),
                HudLayout.place(HudLayout.Anchor.BOTTOM_CENTER, 100, 80, 20, 10, 3, 4));
        assertEquals(new HudLayout.Box(77, 66, 20, 10),
                HudLayout.place(HudLayout.Anchor.BOTTOM_RIGHT, 100, 80, 20, 10, 3, 4));
    }

    @Test
    void offsetsCanBeNegativeAndBoxesCanExtendPastScreen() {
        assertEquals(new HudLayout.Box(-5, -7, 20, 10),
                HudLayout.place(HudLayout.Anchor.TOP_LEFT, 100, 80, 20, 10, -5, -7));
        assertEquals(new HudLayout.Box(85, 77, 20, 10),
                HudLayout.place(HudLayout.Anchor.BOTTOM_RIGHT, 100, 80, 20, 10, -5, -7));
        assertEquals(new HudLayout.Box(-20, -15, 30, 20),
                HudLayout.place(HudLayout.Anchor.BOTTOM_RIGHT, 10, 5, 30, 20, 0, 0));
    }

    @Test
    void centersBox() {
        assertEquals(new HudLayout.Box(40, 35, 20, 10), HudLayout.center(100, 80, 20, 10));
    }

    @Test
    void stacksFromTopLeftAndReturnsImmutableList() {
        List<HudLayout.Box> boxes = HudLayout.stack(HudLayout.Anchor.TOP_LEFT, 100, 80,
                Arrays.asList(new int[] {10, 5}, new int[] {12, 7}, new int[] {8, 3}),
                2, 4, 6);
        assertEquals(Arrays.asList(new HudLayout.Box(4, 6, 10, 5),
                new HudLayout.Box(4, 13, 12, 7), new HudLayout.Box(4, 22, 8, 3)), boxes);
        assertThrows(UnsupportedOperationException.class, () -> boxes.add(new HudLayout.Box(0, 0, 1, 1)));
    }

    @Test
    void stacksUpFromBottomRight() {
        List<HudLayout.Box> boxes = HudLayout.stack(HudLayout.Anchor.BOTTOM_RIGHT, 100, 80,
                Arrays.asList(new int[] {10, 5}, new int[] {20, 8}), 3, 4, 6);
        assertEquals(Arrays.asList(new HudLayout.Box(86, 69, 10, 5),
                new HudLayout.Box(76, 58, 20, 8)), boxes);
        assertEquals(74, boxes.get(0).bottom());
    }

    @Test
    void stacksMiddleDownAndHandlesEmptyOrNullSizes() {
        assertEquals(Collections.singletonList(new HudLayout.Box(77, 41, 20, 10)),
                HudLayout.stack(HudLayout.Anchor.MIDDLE_RIGHT, 100, 80,
                        Collections.singletonList(new int[] {20, 10}), 2, 3, 6));
        assertTrue(HudLayout.stack(HudLayout.Anchor.TOP_LEFT, 100, 80,
                Collections.<int[]>emptyList(), 2, 0, 0).isEmpty());
        assertTrue(HudLayout.stack(HudLayout.Anchor.TOP_LEFT, 100, 80,
                null, 2, 0, 0).isEmpty());
    }

    @Test
    void boxGeometryAndValueEquality() {
        HudLayout.Box box = new HudLayout.Box(2, 3, 10, 8);
        HudLayout.Box same = new HudLayout.Box(2, 3, 10, 8);
        assertEquals(12, box.right());
        assertEquals(11, box.bottom());
        assertTrue(box.contains(2, 3));
        assertTrue(box.contains(12, 11));
        assertFalse(box.contains(13, 11));
        assertFalse(box.contains(12, 12));
        assertEquals(box, same);
        assertEquals(box.hashCode(), same.hashCode());
        assertNotEquals(box, new HudLayout.Box(2, 3, 9, 8));
        assertTrue(box.toString().contains("width=10"));
    }

    @Test
    void snapsToGuiPixelGrid() {
        assertEquals(1.0D, HudLayout.snapToPixel(1.4D, 1));
        assertEquals(1.5D, HudLayout.snapToPixel(1.4D, 2));
        assertEquals(1.3333333333333333D, HudLayout.snapToPixel(1.4D, 3));
        assertEquals(-1.5D, HudLayout.snapToPixel(-1.4D, 2));
        assertEquals(1.0D, HudLayout.snapToPixel(1.4D, 0));
    }
}
