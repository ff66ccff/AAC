package dev.aac.core.modules;

import dev.aac.core.modules.AntiBotModel.EntityInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static dev.aac.core.modules.AntiBotModel.isBot;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AntiBotModelTest {
    @ParameterizedTest
    @ValueSource(strings = {"hYpIxEl", "hYpIxEl_2"})
    void hypixelModesFlagInvalidNamesAndMissingPing(String mode) {
        assertTrue(isBot(entity(10, true, true, false, false), mode, false, false, false));
        assertTrue(isBot(entity(10, true, false, true, false), mode, false, false, false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"HYPIXEL", "HYPIXEL_2"})
    void hypixelModesAcceptTenTicksButRejectNine(String mode) {
        assertTrue(isBot(entity(9, true, true, true, false), mode, false, false, false));
        assertFalse(isBot(entity(10, true, true, true, false), mode, false, false, false));
    }

    @Test
    void onlyHypixel2FlagsMissingArmorAndDuplicateNames() {
        EntityInfo withoutArmor = entity(10, false, true, true, false);
        EntityInfo withDuplicateName = entity(10, true, true, true, true);

        assertTrue(isBot(withoutArmor, "HYPIXEL_2", false, false, false));
        assertTrue(isBot(withDuplicateName, "HYPIXEL_2", false, false, false));
        assertFalse(isBot(withoutArmor, "HYPIXEL", true, false, false));
        assertFalse(isBot(withDuplicateName, "HYPIXEL", false, false, false));
    }

    @Test
    void customAppliesEachRequirementOnlyWhenEnabled() {
        EntityInfo invalidName = entity(10, true, true, false, false);
        EntityInfo withoutArmor = entity(10, false, true, true, false);
        EntityInfo withoutPing = entity(10, true, false, true, false);

        assertTrue(isBot(invalidName, "cUsToM", false, false, true));
        assertFalse(isBot(invalidName, "CUSTOM", true, true, false));
        assertTrue(isBot(withoutArmor, "CUSTOM", true, false, false));
        assertFalse(isBot(withoutArmor, "CUSTOM", false, true, true));
        assertTrue(isBot(withoutPing, "CUSTOM", false, true, false));
        assertFalse(isBot(withoutPing, "CUSTOM", true, false, true));
    }

    @Test
    void customIgnoresAgeAndDuplicateNames() {
        assertFalse(isBot(entity(9, true, true, true, true), "CUSTOM", true, true, true));
        assertFalse(isBot(entity(10, true, true, true, true), "CUSTOM", true, true, true));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"UNKNOWN"})
    void unrecognizedModeDoesNotFlagAnEntity(String mode) {
        assertFalse(isBot(entity(9, false, false, false, true), mode, true, true, true));
    }

    @Test
    void nullEntityIsFlaggedEvenWithoutAMode() {
        assertTrue(isBot(null, null, false, false, false));
        assertTrue(isBot(null, "CUSTOM", false, false, false));
    }

    private static EntityInfo entity(int ticks, boolean hasArmor, boolean hasPing,
                                     boolean validName, boolean duplicateName) {
        return new EntityInfo("Player", 1.0, 2.0, 3.0, ticks, hasArmor, hasPing,
                validName, duplicateName);
    }
}
