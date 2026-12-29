package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatSpammerModuleTest {
    @Test
    void settingsHaveExpectedDefaultsAndBounds() {
        ChatSpammerModule module = new ChatSpammerModule();

        assertEquals("chat_spammer", module.id());
        assertEquals(dev.aac.core.state.Category.WORLD, module.category());
        assertEquals("ORDER", module.setting("mode").asModeName());
        assertEquals(2.0, module.setting("delay").asNumber());
        assertEquals("AAC", module.setting("lines").asText());
        module.setting("delay").setNumber(-1.0);
        assertEquals(0.5, module.setting("delay").asNumber());
        module.setting("delay").setNumber(10.7);
        assertEquals(10.0, module.setting("delay").asNumber());
    }

    @Test
    void firstCallStartsClockAndOrderModeRotatesOnCadence() {
        ChatSpammerModule module = enabledModule();
        module.setting("delay").setNumber(0.5);
        module.setting("lines").setText("one\ntwo\nthree");

        assertNull(module.nextMessage(1_000_000_000L));
        assertFalse(module.isReady(1_499_999_999L));
        assertTrue(module.isReady(1_500_000_000L));
        assertEquals("one", module.nextMessage(1_500_000_000L));
        assertEquals("two", module.nextMessage(2_000_000_000L));
        assertEquals("three", module.nextMessage(2_500_000_000L));
        assertEquals("one", module.nextMessage(3_000_000_000L));
    }

    @Test
    void randomModeDoesNotRepeatPreviousLine() {
        ChatSpammerModule module = enabledModule();
        module.setting("delay").setNumber(0.5);
        module.setting("mode").setMode("RANDOM");
        module.setting("lines").setText("left\nright");

        assertNull(module.nextMessage(0L));
        String first = module.nextMessage(500_000_000L);
        String second = module.nextMessage(1_000_000_000L);
        assertTrue("left".equals(first) || "right".equals(first));
        assertTrue("left".equals(second) || "right".equals(second));
        assertFalse(first.equals(second));
    }

    @Test
    void disabledEmptyAndLifecycleResetCasesReturnNull() {
        ChatSpammerModule module = new ChatSpammerModule();
        assertNull(module.nextMessage(0L));
        assertFalse(module.isReady(1_000_000_000L));

        module.setEnabled(true);
        module.setting("lines").setText("");
        assertNull(module.nextMessage(0L));
        assertNull(module.nextMessage(2_000_000_000L));

        module.setting("lines").setText("again");
        assertEquals("again", module.nextMessage(3_000_000_000L));
        module.onWorldLeave((GameApi) null);
        assertNull(module.nextMessage(4_000_000_000L));
        assertEquals("again", module.nextMessage(6_000_000_000L));
        module.setEnabled(false);
        assertNull(module.nextMessage(6_000_000_000L));
    }

    private static ChatSpammerModule enabledModule() {
        ChatSpammerModule module = new ChatSpammerModule();
        module.setEnabled(true);
        return module;
    }
}
