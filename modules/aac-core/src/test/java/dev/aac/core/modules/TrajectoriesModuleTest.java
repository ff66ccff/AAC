package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class TrajectoriesModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        TrajectoriesModule module = new TrajectoriesModule();

        assertEquals("trajectories", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("LINE", module.setting("mode").asModeName());
        assertEquals(80.0, module.setting("max_ticks").asNumber(), 0.0);
        assertEquals(0.05, module.setting("step").asNumber(), 0.0);
        assertTrue(module.setting("only_while_holding").asBool());
    }

    @Test
    void mapsEachModeToLineAndDots() {
        TrajectoriesModule module = new TrajectoriesModule();

        assertTrue(module.drawLine());
        assertFalse(module.drawDots());

        module.setting("mode").setMode("DOTS");
        assertFalse(module.drawLine());
        assertTrue(module.drawDots());

        module.setting("mode").setMode("LINE_DOTS");
        assertTrue(module.drawLine());
        assertTrue(module.drawDots());
    }

    @Test
    void returnsNoSamplesWhileDisabled() {
        TrajectoriesModule module = new TrajectoriesModule();

        assertArrayEquals(new double[0], module.sample(1.0, 2.0, 3.0, 1.0, 1.0, 1.0, 0.0));
    }

    @Test
    void passesMaxTicksToTrajectoryModel() {
        TrajectoriesModule module = new TrajectoriesModule();
        module.setEnabled(true);
        module.setting("max_ticks").setNumber(30.0);

        double[] points = module.sample(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);

        assertEquals(90, points.length);
    }

    @Test
    void passesStepToTrajectoryModel() {
        TrajectoriesModule module = new TrajectoriesModule();
        module.setEnabled(true);
        module.setting("max_ticks").setNumber(20.0);
        module.setting("step").setNumber(0.1);

        double[] points = module.sample(0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0);

        assertEquals(60, points.length);
        assertArrayEquals(new double[] {0.0, 0.0, 0.0, 0.1, 0.0, 0.0,
                0.2, 0.0, 0.0}, new double[] {
                points[0], points[1], points[2], points[3], points[4], points[5],
                points[6], points[7], points[8]}, 1e-12);
    }
}
