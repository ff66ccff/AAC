package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks reconnect settings, timing, filters and probability. */
class AutoReconnectModuleTest {
    private final AutoReconnectModule module = new AutoReconnectModule();

    @Test
    void registersWorldModuleAndSettings() {
        assertEquals("auto_reconnect", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals(10, module.settings().size());
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"LEGIT", "FAST"}, mode.modes());
        assertEquals("LEGIT", mode.asModeName());
        Setting delay = module.setting("delay");
        assertEquals(2000.0, delay.asNumber());
        assertEquals(500.0, delay.min());
        assertEquals(10000.0, delay.max());
        assertEquals(500.0, delay.step());
        assertEquals(100.0, module.setting("chance").asNumber());
        assertTrue(module.setting("only_kicked").asBool());
    }

    @Test
    void firstEligibleDisconnectAttemptsImmediatelyAndThenWaitsForDelay() {
        module.setEnabled(true);
        assertTrue(module.shouldReconnect(true, true, 10_000_000_000L));
        assertFalse(module.shouldReconnect(true, true, 11_999_999_999L));
        assertTrue(module.shouldReconnect(true, true, 12_000_000_000L));
    }

    @Test
    void reconnectResetsAttemptTiming() {
        module.setEnabled(true);
        assertTrue(module.shouldReconnect(true, true, 5_000_000_000L));
        module.onReconnected();
        assertTrue(module.shouldReconnect(true, true, 5_000_000_001L));
    }

    @Test
    void requiresEnabledAndDisconnectedState() {
        assertFalse(module.shouldReconnect(true, true, 0L));
        module.setEnabled(true);
        assertFalse(module.shouldReconnect(false, true, 0L));
        assertTrue(module.shouldReconnect(true, true, 0L));
    }

    @Test
    void onlyKickedRejectsOrdinaryDisconnects() {
        module.setEnabled(true);
        assertFalse(module.shouldReconnect(true, false, 1_000_000_000L));
        assertTrue(module.shouldReconnect(true, true, 1_000_000_000L));
        module.setting("only_kicked").setBool(false);
        module.onReconnected();
        assertTrue(module.shouldReconnect(true, false, 1_000_000_001L));
    }

    @Test
    void chanceControlsEligibleAttempts() {
        module.setEnabled(true);
        module.setRngForTests(new Rng(42L));
        module.setting("chance").setNumber(0.0);
        assertTrue(module.shouldReconnect(true, true, 1_000_000_000L));
        assertFalse(module.shouldReconnect(true, true, 2_999_999_999L));
        assertFalse(module.shouldReconnect(true, true, 3_000_000_000L));
        module.setting("chance").setNumber(100.0);
        assertFalse(module.shouldReconnect(true, true, 4_999_999_999L));
        assertTrue(module.shouldReconnect(true, true, 5_000_000_000L));
    }

    @Test
    void injectedRandomSourceControlsIntermediateChance() {
        module.setEnabled(true);
        module.setting("chance").setNumber(50.0);
        module.setRngForTests(new Rng(2718L));
        Rng expected = new Rng(2718L);
        for (int attempt = 0; attempt < 8; attempt++) {
            long now = 1_000_000_000L + attempt * 2_000_000_000L;
            boolean shouldReconnect = attempt == 0 || expected.chance(0.5);
            assertEquals(shouldReconnect, module.shouldReconnect(true, true, now));
        }
    }
}
