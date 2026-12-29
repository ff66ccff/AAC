package dev.aac.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests pointer-based HUD widget dragging. */
final class HudDragModelTest {
    @Test
    void dragBeforeBeginReturnsIdleResult() {
        HudDragModel model = new HudDragModel();

        HudDragModel.Result result = model.drag(30, 40, 20, 10, 100, 80, 6);

        assertEquals(0, result.x);
        assertEquals(0, result.y);
        assertFalse(result.moved);
        assertFalse(model.dragging());
        assertNull(model.activeId());
    }

    @Test
    void dragPreservesPointerOffsetAndReportsMovement() {
        HudDragModel model = new HudDragModel();
        model.begin("armor", 20, 15, 25, 19);

        HudDragModel.Result result = model.drag(45, 39, 20, 10, 200, 100, 0);

        assertEquals(40, result.x);
        assertEquals(35, result.y);
        assertTrue(result.moved);
        assertEquals("armor", model.activeId());
        assertTrue(model.dragging());
    }

    @Test
    void dragSnapsNearScreenEdgesAndCenter() {
        HudDragModel model = new HudDragModel();
        model.begin("status", 30, 30, 30, 30);

        HudDragModel.Result edge = model.drag(4, 4, 20, 20, 100, 100, 5);
        assertEquals(0, edge.x);
        assertEquals(0, edge.y);

        HudDragModel.Result center = model.drag(42, 42, 20, 20, 100, 100, 3);
        assertEquals(40, center.x);
        assertEquals(40, center.y);
    }

    @Test
    void dragClampsToScreenAndOversizedWidgetsToOrigin() {
        HudDragModel model = new HudDragModel();
        model.begin("status", 20, 20, 20, 20);

        HudDragModel.Result result = model.drag(500, 500, 20, 10, 100, 60, 0);
        assertEquals(80, result.x);
        assertEquals(50, result.y);

        model.begin("oversized", 0, 0, 0, 0);
        result = model.drag(50, 50, 120, 90, 100, 60, 0);
        assertEquals(0, result.x);
        assertEquals(0, result.y);
    }

    @Test
    void negativeSnapThresholdBehavesAsZero() {
        HudDragModel model = new HudDragModel();
        model.begin("status", 30, 30, 30, 30);

        HudDragModel.Result result = model.drag(39, 39, 20, 20, 100, 100, -4);

        assertEquals(39, result.x);
        assertEquals(39, result.y);
    }

    @Test
    void endClearsDragAndNullIdIsIgnored() {
        HudDragModel model = new HudDragModel();
        model.begin("status", 10, 12, 12, 14);
        model.begin(null, 70, 70, 80, 80);

        assertEquals("status", model.activeId());
        HudDragModel.Result result = model.drag(22, 24, 20, 20, 100, 100, 0);
        assertEquals(20, result.x);
        assertEquals(22, result.y);

        model.end();
        assertFalse(model.dragging());
        assertNull(model.activeId());
        result = model.drag(50, 50, 20, 20, 100, 100, 0);
        assertEquals(0, result.x);
        assertEquals(0, result.y);
        assertFalse(result.moved);
    }
}
