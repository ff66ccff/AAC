package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class BacktrackModuleTest {
    @Test
    void identityAndSettingsMatchContract() {
        BacktrackModule module = new BacktrackModule();

        assertEquals("backtrack", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(100.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(50.0, module.setting("min").asNumber(), 0.0);
        assertEquals(150.0, module.setting("max").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").min(), 0.0);
        assertEquals(500.0, module.setting("delay").max(), 0.0);
        assertEquals(10.0, module.setting("delay").step(), 0.0);
        assertTrue(module.setting("min").isVisible());
        assertTrue(module.setting("max").isVisible());
        assertFalse(module.setting("delay").isVisible());
        module.setting("mode").setMode("STATIC");
        assertTrue(module.setting("delay").isVisible());
        assertFalse(module.setting("min").isVisible());
        assertFalse(module.setting("max").isVisible());
    }

    @Test
    void emptyHistoryReturnsNull() {
        assertNull(new BacktrackModule().delayedPosition(1_000_000_000L));
    }

    @Test
    void staticModeReturnsThePositionAtTheConfiguredAge() {
        BacktrackModule module = new BacktrackModule();
        module.setting("mode").setMode("STATIC");
        module.setting("delay").setNumber(100.0);
        module.record(0L, 0.0, 0.0, 0.0);
        module.record(50_000_000L, 5.0, 5.0, 5.0);
        module.record(100_000_000L, 10.0, 10.0, 10.0);
        module.record(150_000_000L, 15.0, 15.0, 15.0);

        assertArrayEquals(new double[] {5.0, 5.0, 5.0},
                module.delayedPosition(150_000_000L), 0.0);
    }

    @Test
    void insufficientHistoryFallsBackToTheMostRecentSample() {
        BacktrackModule module = new BacktrackModule();
        module.setting("mode").setMode("STATIC");
        module.setting("delay").setNumber(100.0);
        module.record(1_000_000_000L, 3.0, 4.0, 5.0);

        assertArrayEquals(new double[] {3.0, 4.0, 5.0},
                module.delayedPosition(1_010_000_000L), 0.0);
    }

    @Test
    void legitModeUsesTheConfiguredRandomDelayRange() {
        BacktrackModule module = new BacktrackModule();
        module.setRngForTests(new Rng(7L));
        for (int i = 0; i <= 100; i++) {
            long time = i * 10_000_000L;
            module.record(time, i, i + 1.0, i + 2.0);
        }

        for (int i = 0; i < 20; i++) {
            double[] position = module.delayedPosition(1_000_000_000L);
            assertTrue(position[0] >= 85.0 && position[0] <= 95.0,
                    "position outside the configured delay range: " + position[0]);
        }
    }

    @Test
    void worldLeaveAndDisableClearTheHistory() {
        BacktrackModule module = new BacktrackModule();
        module.record(1L, 1.0, 2.0, 3.0);
        module.onWorldLeave(new FakeGame());
        assertNull(module.delayedPosition(1L));

        module.record(2L, 4.0, 5.0, 6.0);
        module.setEnabled(true);
        module.setEnabled(false);
        assertNull(module.delayedPosition(2L));
    }
}
