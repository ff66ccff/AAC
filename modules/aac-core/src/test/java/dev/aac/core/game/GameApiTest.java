package dev.aac.core.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Tests the optional default capabilities of the game bridge interface. */
class GameApiTest {
    @Test
    void optionalCapabilitiesHaveSafeDefaults() {
        StubGame game = new StubGame();

        assertFalse(game.isSneaking());
        assertEquals(0, game.selectedSlot());
        assertEquals(-1L, game.worldTime());
        assertEquals(0, game.playerLevel());
        assertFalse(game.backKeyDown());

        game.setSneaking(true);
        game.setSelectedSlot(4);
        game.swing();
        game.setWorldTime(120L);
        game.jump();

        assertFalse(game.isSneaking());
        assertEquals(0, game.selectedSlot());
        assertEquals(-1L, game.worldTime());
    }

    @Test
    void sendChatDelegatesToTheRequiredChatMethod() {
        StubGame game = new StubGame();

        game.sendChat("hello");

        assertEquals("hello", game.lastChat);
        assertEquals(1, game.chatCalls);
    }

    @Test
    void optionalDefaultsDoNotRequireExtraState() {
        StubGame game = new StubGame();

        assertNull(game.lastChat);
        assertEquals(0, game.chatCalls);
    }

    private static final class StubGame implements GameApi {
        private String lastChat;
        private int chatCalls;

        @Override public boolean inGame() { return true; }
        @Override public boolean inWorld() { return true; }
        @Override public double playerX() { return 0.0D; }
        @Override public double playerY() { return 0.0D; }
        @Override public double playerZ() { return 0.0D; }
        @Override public float yaw() { return 0.0F; }
        @Override public float pitch() { return 0.0F; }
        @Override public void setYaw(float value) { }
        @Override public void setPitch(float value) { }
        @Override public float playerHealth() { return 20.0F; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean value) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return 0L; }
        @Override public void chat(String text) {
            lastChat = text;
            chatCalls++;
        }
        @Override public void notify(String text) { }
    }
}
