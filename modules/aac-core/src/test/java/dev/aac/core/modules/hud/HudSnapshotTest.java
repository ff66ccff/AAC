package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HudSnapshotTest {
    @Test
    void formatsPositionDirectionAndFpsLines() {
        HudSnapshot snapshot = new HudSnapshot();
        snapshot.setPosition(-12.36D, 64.0D, 3.14D);
        snapshot.yaw = 45.0F;
        snapshot.fps = 144;

        assertEquals(-12.36D, snapshot.x);
        assertEquals(64.0D, snapshot.y);
        assertEquals(3.14D, snapshot.z);
        assertEquals("XYZ: -12.4 / 64.0 / 3.1", snapshot.coordsLine());
        assertEquals("SW", snapshot.directionLine());
        assertEquals("FPS: 144", snapshot.fpsLine());
    }

    @Test
    void includesRequestedLinesInOrderAndReturnsImmutableLists() {
        HudSnapshot snapshot = new HudSnapshot();
        snapshot.setPosition(1.0D, 2.0D, 3.0D);
        snapshot.yaw = -90.0F;
        snapshot.fps = 60;

        assertEquals(Arrays.asList("XYZ: 1.0 / 2.0 / 3.0 E", "FPS: 60"),
                snapshot.toLines(true, true));
        assertEquals(Collections.singletonList("XYZ: 1.0 / 2.0 / 3.0 E"),
                snapshot.toLines(true, false));
        assertEquals(Collections.singletonList("FPS: 60"), snapshot.toLines(false, true));
        List<String> empty = snapshot.toLines(false, false);
        assertEquals(Collections.emptyList(), empty);
        assertThrows(UnsupportedOperationException.class, () -> empty.add("extra"));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.toLines(true, true).clear());
    }
}
