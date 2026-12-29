package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoordsFpsModelTest {
    private final CoordsFpsModel model = new CoordsFpsModel();

    @Test
    void appendsDirectionToCoordsBeforeFpsByDefault() {
        assertTrue(model.showCoords());
        assertTrue(model.showDirection());
        assertTrue(model.showFps());
        assertEquals(Arrays.asList("XYZ: -12.4 / 64.0 / 3.1 SW", "FPS: 144"),
                model.lines(-12.36, 64, 3.14, 45f, 144));

        model.setShowFps(false);
        assertEquals(Collections.singletonList("XYZ: -12.4 / 64.0 / 3.1 SW"),
                model.lines(-12.36, 64, 3.14, 45f, 144));
    }

    @Test
    void hidesDirectionWithoutLeavingATrailingSpace() {
        model.setShowDirection(false);
        assertEquals(Arrays.asList("XYZ: 1.0 / 2.0 / 3.0", "FPS: 60"),
                model.lines(1, 2, 3, 90f, 60));

        model.setShowFps(false);
        assertEquals(Collections.singletonList("XYZ: 1.0 / 2.0 / 3.0"),
                model.lines(1, 2, 3, 90f, 60));
    }

    @Test
    void showsFacingOnItsOwnLineWhenCoordsAreHidden() {
        model.setShowCoords(false);
        assertEquals(Arrays.asList("Facing E", "FPS: 90"), model.lines(1, 2, 3, -90f, 90));

        model.setShowFps(false);
        assertEquals(Collections.singletonList("Facing NW"), model.lines(1, 2, 3, 495f, 90));
    }

    @Test
    void showsOnlyFpsOrNoLinesWhenCoordsAndDirectionAreHidden() {
        model.setShowCoords(false);
        model.setShowDirection(false);
        assertEquals(Collections.singletonList("FPS: 0"), model.lines(1, 2, 3, 0f, 0));

        model.setShowFps(false);
        List<String> empty = model.lines(1, 2, 3, 0f, 0);
        assertTrue(empty.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> empty.add("extra"));
    }

    @Test
    void keepsEarlierLinesImmutableAcrossUpdates() {
        List<String> first = model.lines(1, 2, 3, 180f, 60);
        assertThrows(UnsupportedOperationException.class, () -> first.set(0, "changed"));
        assertThrows(UnsupportedOperationException.class, first::clear);

        model.setShowCoords(false);
        assertEquals(Arrays.asList("Facing S", "FPS: 30"), model.lines(4, 5, 6, 0f, 30));
        assertEquals(Arrays.asList("XYZ: 1.0 / 2.0 / 3.0 N", "FPS: 60"), first);
    }
}
