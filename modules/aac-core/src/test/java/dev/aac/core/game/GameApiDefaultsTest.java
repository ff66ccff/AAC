package dev.aac.core.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Verifies safe behavior of optional GameApi capabilities. */
class GameApiDefaultsTest {
    @Test
    void optionalDefaultsReturnSafeValues() {
        GameApi game = new MinimalGameApi();

        assertFalse(game.isSneaking());
        assertEquals(0, game.selectedSlot());
        assertEquals(-1L, game.worldTime());
        assertEquals(0, game.playerLevel());
        assertFalse(game.backKeyDown());
    }

    @Test
    void optionalActionsCanBeCalledSafely() {
        GameApi game = new MinimalGameApi();

        assertDoesNotThrow(() -> game.leftClick());
        assertDoesNotThrow(() -> game.rightClick());
        assertDoesNotThrow(() -> game.setSprinting(true));
        assertDoesNotThrow(() -> game.setSneaking(true));
        assertDoesNotThrow(() -> game.setSelectedSlot(4));
        assertDoesNotThrow(() -> game.swing());
        assertDoesNotThrow(() -> game.sendChat("hello"));
        assertDoesNotThrow(() -> game.setWorldTime(1200L));
        assertDoesNotThrow(() -> game.jump());
    }

    @Test
    void stringArgumentCanBeNull() {
        GameApi game = new MinimalGameApi();

        assertDoesNotThrow(() -> game.sendChat(null));
    }

    private static final class MinimalGameApi implements GameApi {
        @Override public boolean inGame() { return false; }
        @Override public boolean inWorld() { return false; }
        @Override public double playerX() { return 0.0; }
        @Override public double playerY() { return 0.0; }
        @Override public double playerZ() { return 0.0; }
        @Override public float yaw() { return 0.0f; }
        @Override public float pitch() { return 0.0f; }
        @Override public void setYaw(float yaw) { }
        @Override public void setPitch(float pitch) { }
        @Override public float playerHealth() { return 0.0f; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean sprinting) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 0; }
        @Override public long tickCount() { return 0L; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }
    }
}
