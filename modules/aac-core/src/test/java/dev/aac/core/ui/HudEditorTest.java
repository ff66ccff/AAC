package dev.aac.core.ui;

import dev.aac.core.modules.hud.HudLayout.Box;
import dev.aac.core.ui.HudStyle.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HudEditorTest {
    private final HudEditorState state = new HudEditorState();
    private final HudEditor editor = new HudEditor(state);

    private void frame() {
        editor.beginFrame(400, 240);
        editor.register("clock", new HudEditor.Item(new Box(80, 60, 80, 20), 80, 20, 5, -3));
        editor.register("armor", new HudEditor.Item(new Box(190, 130, 60, 50), 60, 50, 0, 0));
    }

    @Test
    void everyCornerKeepsOppositePointFixedAndCommitsOneHistoryEntry() {
        for (int sx : new int[]{-1, 1}) {
            for (int sy : new int[]{-1, 1}) {
                frame();
                editor.select("clock");
                int x = sx < 0 ? 80 : 160;
                int y = sy < 0 ? 60 : 80;
                editor.press(x, y, false);
                editor.move(x + sx * 20, y + sy * 5, false);
                editor.move(x + sx * 40, y + sy * 10, false);
                assertFalse(editor.history(false));
                assertTrue(editor.release());
                assertEquals(150, state.style("clock").percent());
                assertArrayEquals(new int[]{sx < 0 ? 35 : 75, sy < 0 ? 53 : 63}, state.position("clock"));
                assertTrue(editor.history(false));
                assertTrue(state.isEmpty());
                assertFalse(editor.history(false));
                assertTrue(editor.history(true));
                assertEquals(150, state.style("clock").percent());
                assertTrue(editor.history(false));
            }
        }
    }

    @Test
    void clickDoesNotSnapOrCreateHistoryAndDragSubtractsModuleOffset() {
        frame();
        editor.press(95, 70, false);
        editor.move(95, 70, false);
        assertFalse(editor.release());
        assertTrue(state.isEmpty());
        editor.press(95, 70, false);
        editor.move(17, 229, false);
        assertEquals(0, editor.guideX());
        assertEquals(240, editor.guideY());
        assertArrayEquals(new int[]{-5, 223}, state.position("clock"));
        assertTrue(editor.release());
        assertEquals(-1, editor.guideX());
        assertTrue(editor.history(false));
        editor.press(95, 70, false);
        editor.move(126, 121, false);
        assertEquals(190, editor.guideX());
        assertEquals(120, editor.guideY()); // Screen center wins a tie with the peer edge.
        assertArrayEquals(new int[]{105, 113}, state.position("clock"));
        editor.move(126, 139, false);
        assertEquals(130, editor.guideY());
        assertArrayEquals(new int[]{105, 133}, state.position("clock"));
        editor.move(126, 121, true);
        assertArrayEquals(new int[]{106, 114}, state.position("clock"));
        assertTrue(editor.release());
        assertFalse(editor.history(true));
    }

    @Test
    void reverseMarqueeMovesGroupAsOneAndLeavesLockedMemberInPlace() {
        frame();
        editor.press(300, 220, false);
        editor.move(85, 61, false);
        assertEquals(2, editor.selected().size());
        assertFalse(editor.release());
        editor.press(95, 70, false);
        editor.move(700, 600, false);
        editor.release();
        assertArrayEquals(new int[]{225, 123}, state.position("clock"));
        assertArrayEquals(new int[]{340, 190}, state.position("armor"));
        editor.history(false);
        editor.select("armor");
        assertTrue(editor.change(Key.LOCKED, 1));
        assertFalse(editor.change(Key.HIDDEN, 1));
        editor.press(95, 70, true);
        assertEquals(2, editor.selected().size());
        editor.cycleGrid();
        assertTrue(editor.nudge(0, 1));
        assertArrayEquals(new int[]{75, 67}, state.position("clock"));
        assertTrue(editor.nudge(0, 1));
        assertArrayEquals(new int[]{75, 71}, state.position("clock"));
        assertNull(state.position("armor"));
        editor.press(210, 144, true);
        assertEquals(1, editor.selected().size());
        assertTrue(editor.change(Key.HIDDEN, 1));
        assertTrue(state.style("clock").hidden());
        assertTrue(editor.reset(false));
        assertTrue(state.style("armor").locked());
        assertTrue(editor.reset(true));
        assertTrue(state.isEmpty());
        assertTrue(editor.history(false));
        assertTrue(state.style("armor").locked());
    }

    @Test
    void gridClampsResizeAndOverlapsRemainSelectable() {
        frame();
        editor.cycleGrid();
        editor.cycleGrid();
        editor.press(95, 70, false);
        editor.move(117, 99, false);
        editor.release();
        assertArrayEquals(new int[]{99, 91}, state.position("clock"));
        editor.history(false);
        editor.press(160, 80, false);
        editor.move(-200, -200, false);
        editor.release();
        assertEquals(50, state.style("clock").percent());
        editor.register("friends", new HudEditor.Item(new Box(80, 60, 80, 20), 80, 20, 0, 0));
        assertEquals("friends", editor.hit(100, 68));
        editor.next();
        assertEquals("armor", editor.primary());
        editor.next();
        assertEquals("friends", editor.primary());
        editor.next();
        assertEquals("clock", editor.primary());
    }

    @Test
    void historyIsBoundedAndClearingAnOverrideRestoresInheritance() {
        frame();
        editor.select("clock");
        for (int i = 0; i <= 70; i++) assertTrue(editor.change(Key.OPACITY, i));
        for (int i = 0; i < 64; i++) assertTrue(editor.history(false));
        assertFalse(editor.history(false));
        assertEquals(6, state.style("clock").get(Key.OPACITY, 88));
        assertTrue(editor.change(Key.OPACITY, null));
        assertEquals(88, state.style("clock").get(Key.OPACITY, 88));
        assertFalse(editor.history(true));
    }
}
