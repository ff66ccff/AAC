package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class AntiBotModuleTest {
    private static AntiBotModule.Candidate candidate(boolean validName, int ticks, boolean armor,
                                                     boolean ping, boolean duplicateName,
                                                     boolean erratic) {
        return new AntiBotModule.Candidate("Target", validName, ticks, armor, ping,
                duplicateName, erratic);
    }

    private static AntiBotModule enabled() {
        AntiBotModule module = new AntiBotModule();
        module.setEnabled(true);
        return module;
    }

    @Test
    void identityAndDefaultSettingsMatchContract() {
        AntiBotModule module = new AntiBotModule();
        assertEquals("anti_bot", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals("HYPIXEL", module.setting("mode").asModeName());
        assertFalse(module.setting("only_ground").asBool());
        assertEquals(20.0, module.setting("ticks").asNumber(), 0.0);
        assertFalse(module.setting("only_ground").isVisible());
        assertFalse(module.setting("ticks").isVisible());
        module.setting("mode").setMode("CUSTOM");
        assertTrue(module.setting("only_ground").isVisible());
        assertTrue(module.setting("ticks").isVisible());
        module.setting("mode").setMode("HYPIXEL_2");
        assertFalse(module.setting("only_ground").isVisible());
        assertFalse(module.setting("ticks").isVisible());
    }

    @Test
    void hypixelFlagsInvalidNameMissingPingAndYoungCandidates() {
        AntiBotModule module = enabled();
        FakeGame game = new FakeGame();
        assertFalse(module.isBot(candidate(true, 10, false, true, true, false), game));
        assertTrue(module.isBot(candidate(false, 10, true, true, false, true), game));
        assertTrue(module.isBot(candidate(true, 10, true, false, false, true), game));
        assertTrue(module.isBot(candidate(true, 9, true, true, false, true), game));
    }

    @Test
    void hypixel2AddsArmorAndDuplicateNameChecks() {
        AntiBotModule module = enabled();
        module.setting("mode").setMode("HYPIXEL_2");
        FakeGame game = new FakeGame();
        assertFalse(module.isBot(candidate(true, 10, true, true, false, false), game));
        assertTrue(module.isBot(candidate(true, 10, false, true, false, false), game));
        assertTrue(module.isBot(candidate(true, 10, true, true, true, false), game));
        assertTrue(module.isBot(candidate(false, 20, true, true, false, true), game));
        assertTrue(module.isBot(candidate(true, 20, true, false, false, true), game));
        assertTrue(module.isBot(candidate(true, 9, true, true, false, true), game));
    }

    @Test
    void customModeUsesConfiguredTicksAndMovementApproximation() {
        AntiBotModule module = enabled();
        module.setting("mode").setMode("CUSTOM");
        module.setting("ticks").setNumber(25.0);
        FakeGame game = new FakeGame();
        assertFalse(module.isBot(candidate(true, 25, false, false, true, false), game));
        assertTrue(module.isBot(candidate(true, 24, false, false, true, true), game));
        assertTrue(module.isBot(candidate(false, 25, false, false, true, true), game));
        module.setting("only_ground").setBool(true);
        assertTrue(module.isBot(candidate(true, 25, false, false, true, false), game));
        assertFalse(module.isBot(candidate(true, 25, false, false, true, true), game));
    }

    @Test
    void disabledOutOfWorldNullCandidateAndNullGameAreNeverFlagged() {
        AntiBotModule module = new AntiBotModule();
        FakeGame game = new FakeGame();
        AntiBotModule.Candidate suspicious = candidate(false, 0, false, false, true, false);
        assertFalse(module.isBot(suspicious, game));
        module.setEnabled(true);
        assertFalse(module.isBot(null, game));
        assertFalse(module.isBot(suspicious, null));
        game.inWorld = false;
        assertFalse(module.isBot(suspicious, game));
    }
}
