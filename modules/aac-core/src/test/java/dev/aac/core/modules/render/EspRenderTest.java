package dev.aac.core.modules.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Tests screen-space ESP geometry helpers. */
public class EspRenderTest {
    private static final float EPSILON = 0.001F;

    @Test
    public void boxLinesReturnsFourEdgesInOrder() {
        EspModel.ScreenRect rect = new EspModel.ScreenRect(10.0F, 20.0F,
                30.0F, 40.0F, true);

        List<EspRender.Line> lines = EspRender.boxLines(rect);

        assertEquals(4, lines.size());
        assertLine(lines.get(0), 10.0F, 20.0F, 40.0F, 20.0F);
        assertLine(lines.get(1), 40.0F, 20.0F, 40.0F, 60.0F);
        assertLine(lines.get(2), 40.0F, 60.0F, 10.0F, 60.0F);
        assertLine(lines.get(3), 10.0F, 60.0F, 10.0F, 20.0F);
    }

    @Test
    public void tracerUsesScreenBottomAndRectangleCenter() {
        EspModel.ScreenRect rect = new EspModel.ScreenRect(10.0F, 20.0F,
                30.0F, 40.0F, true);

        EspRender.Line line = EspRender.tracer(800.0F, 600.0F, rect);

        assertLine(line, 400.0F, 600.0F, 25.0F, 40.0F);
    }

    @Test
    public void invalidRectanglesReturnEmptyOrNull() {
        EspModel.ScreenRect invalid = new EspModel.ScreenRect(10.0F, 20.0F,
                30.0F, 40.0F, false);

        assertTrueEmpty(EspRender.boxLines(invalid));
        assertNull(EspRender.tracer(800.0F, 600.0F, invalid));
        assertNull(EspRender.healthBar(invalid, 5.0D, 10.0D, 3.0F));
        assertNull(EspRender.healthBar(null, 5.0D, 10.0D, 3.0F));
        assertNull(EspRender.healthBar(new EspModel.ScreenRect(0.0F, 0.0F,
                10.0F, 10.0F, true), 5.0D, 0.0D, 3.0F));
    }

    @Test
    public void healthBarClampsFractionAndAlignsToBottom() {
        EspModel.ScreenRect rect = new EspModel.ScreenRect(10.0F, 20.0F,
                30.0F, 40.0F, true);

        assertArrayEquals(new float[] {7.0F, 20.0F, 2.0F, 40.0F},
                EspRender.healthBar(rect, 10.0D, 10.0D, 3.0F), EPSILON);
        assertArrayEquals(new float[] {7.0F, 40.0F, 2.0F, 20.0F},
                EspRender.healthBar(rect, 5.0D, 10.0D, 3.0F), EPSILON);
        assertArrayEquals(new float[] {7.0F, 60.0F, 2.0F, 0.0F},
                EspRender.healthBar(rect, 0.0D, 10.0D, 3.0F), EPSILON);
    }

    private static void assertLine(EspRender.Line line, float x1, float y1,
            float x2, float y2) {
        assertEquals(x1, line.x1, EPSILON);
        assertEquals(y1, line.y1, EPSILON);
        assertEquals(x2, line.x2, EPSILON);
        assertEquals(y2, line.y2, EPSILON);
    }

    private static void assertTrueEmpty(List<EspRender.Line> lines) {
        assertFalse(lines == null);
        assertEquals(0, lines.size());
    }
}
