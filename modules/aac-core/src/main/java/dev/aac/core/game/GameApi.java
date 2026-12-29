package dev.aac.core.game;

/** Narrow view of the running Minecraft client exposed to modules. Implemented by the game bridge. */
public interface GameApi {
    boolean inGame();
    boolean inWorld();
    double playerX();
    double playerY();
    double playerZ();
    float yaw();
    float pitch();
    void setYaw(float yaw);
    void setPitch(float pitch);
    float playerHealth();
    int playerHurtTime();
    boolean isSprinting();
    void setSprinting(boolean sprinting);
    boolean attackKeyDown();
    boolean useKeyDown();
    boolean forwardKeyDown();
    boolean jumpKeyDown();
    void leftClick();
    void rightClick();
    int fps();
    long tickCount();
    /** Pushes a chat message to the player (may be a no-op in tests). */
    void chat(String text);
    /** A short on-screen notification (may be a no-op in tests). */
    void notify(String text);
}
