package dev.aac.core.modules.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeathScreenModelTest {

    @Test
    void recognizesDeathScreenNamesIgnoringCase() {
        assertTrue(DeathScreenModel.isDeathScreen("GuiGameOver"));
        assertTrue(DeathScreenModel.isDeathScreen("net.minecraft.client.gui.GuiGameOver"));
        assertTrue(DeathScreenModel.isDeathScreen("DeathScreen"));
        assertTrue(DeathScreenModel.isDeathScreen("client.DeAtHsCrEeNOverlay"));
        assertFalse(DeathScreenModel.isDeathScreen(null));
        assertFalse(DeathScreenModel.isDeathScreen("GuiDisconnected"));
        assertFalse(DeathScreenModel.isDeathScreen("GameplayScreen"));
    }

    @Test
    void recognizesDisconnectScreenNamesIgnoringCase() {
        assertTrue(DeathScreenModel.isDisconnectScreen("GuiDisconnected"));
        assertTrue(DeathScreenModel.isDisconnectScreen("net.minecraft.GuiDisconnectedScreen"));
        assertTrue(DeathScreenModel.isDisconnectScreen("Disconnected"));
        assertTrue(DeathScreenModel.isDisconnectScreen("client.dIsCoNnEcTeDOverlay"));
        assertFalse(DeathScreenModel.isDisconnectScreen(null));
        assertFalse(DeathScreenModel.isDisconnectScreen("DeathScreen"));
        assertFalse(DeathScreenModel.isDisconnectScreen("ConnectionScreen"));
    }

    @Test
    void calculatesTicksSinceAndRejectsInvalidTicks() {
        assertEquals(5L, DeathScreenModel.ticksSince(15L, 10L));
        assertEquals(0L, DeathScreenModel.ticksSince(10L, 10L));
        assertEquals(-1L, DeathScreenModel.ticksSince(10L, -1L));
        assertEquals(-1L, DeathScreenModel.ticksSince(9L, 10L));
    }
}
