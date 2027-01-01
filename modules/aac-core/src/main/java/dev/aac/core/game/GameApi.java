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

    // Optional capabilities: defaults keep existing test doubles and older bridges working.

    /** Stable by identity while one world is loaded, including across successive active ticks. */
    default Object worldIdentity() { return this; }

    /** Release automation-owned input, timers and queued work immediately on emergency shutdown. */
    default void onPanic() { }

    /** Whether the local player is sneaking. */
    default boolean isSneaking() { return false; }

    /** Toggles sneaking on the local player when the bridge supports it. */
    default void setSneaking(boolean sneaking) { }

    /** Selected hotbar slot (0..8). */
    default int selectedSlot() { return 0; }

    /** Changes the selected hotbar slot (0..8) when the bridge supports it. */
    default void setSelectedSlot(int slot) { }

    /** Plays the hand swing animation. */
    default void swing() { }

    /** Sends a chat line to the server (falls back to the local chat display). */
    default void sendChat(String text) { chat(text); }

    /** World time in ticks, or -1 when unavailable. */
    default long worldTime() { return -1L; }

    /** Sets the client-side world time when the bridge supports it. */
    default void setWorldTime(long time) { }

    /** Player experience level, or 0 when unavailable. */
    default int playerLevel() { return 0; }

    /** Whether the backwards movement key is held. */
    default boolean backKeyDown() { return false; }

    /** Jumps once when the bridge supports it. */
    default void jump() { }

    /** Whether the held item is classified as a weapon (sword/axe). */
    default boolean holdingWeapon() { return false; }

    /** Whether the held item is classified as a placeable block. */
    default boolean holdingBlock() { return false; }

    /** Whether the player is currently mining a block. */
    default boolean breakingBlock() { return false; }

    /** Whether an inventory/container screen is open. */
    default boolean containerOpen() { return false; }

    /** Mouse sensitivity in [0,1], or a negative value when the bridge does not expose it. */
    default float mouseSensitivity() { return -1f; }

    /**
     * Whether the crosshair/attack target is another player. Bridges return false when there is
     * no target or the target type is unknown.
     */
    default boolean targetIsPlayer() { return false; }

    /**
     * Whether the crosshair/attack target is a living entity. The default is permissive so test
     * doubles and older bridges keep the previous behaviour; game bridges return false for air.
     */
    default boolean targetIsLiving() { return true; }

    /** Remaining hurt/respawn immunity ticks of the target, or 0 when unknown. */
    default int targetHurtTime() { return 0; }

    /** Squared distance from the player to the current target, or 0 when unknown. */
    default double targetDistanceSq() { return 0.0; }

    /**
     * Whether the target is facing the player within {@code fov} degrees (Raven XD's
     * "away from player" check uses a target yaw delta of 90 degrees). Unknown targets return true.
     */
    default boolean targetFacingPlayer(float fov) { return true; }
}
