package dev.aac.core.modules;

import dev.aac.core.game.GameApi;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** Tick-driven fake {@link GameApi} shared by the module tests. */
final class FakeGame implements GameApi {
    boolean inGame = true;
    boolean inWorld = true;
    float yaw;
    float pitch;
    float health = 20.0f;
    int hurtTime;
    boolean sprinting;
    boolean attackKey;
    boolean useKey;
    boolean forwardKey;
    boolean backKey;
    boolean sneaking;
    boolean jumpKey;
    boolean holdingWeapon;
    boolean holdingBlock;
    boolean breakingBlock;
    boolean containerOpen;
    boolean targetIsPlayer;
    boolean targetIsLiving = true;
    int targetHurtTime;
    double targetDistanceSq;
    boolean targetFacingPlayer = true;
    int fps = 60;
    long ticks;
    boolean autoTick = true;
    int sprintSetCalls;
    int leftClicks;
    int swingCalls;
    float mouseSensitivity = -1f;
    int rightClicks;
    final List<Long> clickTimes = new ArrayList<Long>();
    final List<String> chat = new ArrayList<String>();

    /** Virtual clock used by the auto clicker tests; advances on each click when autoTick is on. */
    long nanoTime = 1_000_000_000L;
    long nanoStepPerClick = 0L;
    final LongSupplier virtualClock = new LongSupplier() {
        @Override
        public long getAsLong() {
            return nanoTime;
        }
    };

    @Override public boolean inGame() { return inGame; }
    @Override public boolean inWorld() { return inWorld; }
    @Override public double playerX() { return 0; }
    @Override public double playerY() { return 0; }
    @Override public double playerZ() { return 0; }
    @Override public float yaw() { return yaw; }
    @Override public float pitch() { return pitch; }
    @Override public void setYaw(float yaw) { this.yaw = yaw; }
    @Override public void setPitch(float pitch) { this.pitch = pitch; }
    @Override public float playerHealth() { return health; }
    @Override public int playerHurtTime() { return hurtTime; }
    @Override public boolean isSprinting() { return sprinting; }
    @Override public void setSprinting(boolean sprinting) {
        this.sprinting = sprinting;
        sprintSetCalls++;
    }
    @Override public boolean attackKeyDown() { return attackKey; }
    @Override public boolean useKeyDown() { return useKey; }
    @Override public boolean forwardKeyDown() { return forwardKey; }
    @Override public boolean backKeyDown() { return backKey; }
    @Override public boolean isSneaking() { return sneaking; }
    @Override public boolean jumpKeyDown() { return jumpKey; }
    @Override public boolean holdingWeapon() { return holdingWeapon; }
    @Override public boolean holdingBlock() { return holdingBlock; }
    @Override public boolean breakingBlock() { return breakingBlock; }
    @Override public boolean containerOpen() { return containerOpen; }
    @Override public void leftClick() {
        leftClicks++;
        clickTimes.add(Long.valueOf(nanoTime));
        if (autoTick) {
            nanoTime += nanoStepPerClick;
        }
    }
    @Override public void rightClick() { rightClicks++; }
    @Override public void swing() { swingCalls++; }
    @Override public float mouseSensitivity() { return mouseSensitivity; }
    @Override public boolean targetIsPlayer() { return targetIsPlayer; }
    @Override public boolean targetIsLiving() { return targetIsLiving; }
    @Override public int targetHurtTime() { return targetHurtTime; }
    @Override public double targetDistanceSq() { return targetDistanceSq; }
    @Override public boolean targetFacingPlayer(float fov) { return targetFacingPlayer; }
    @Override public int fps() { return fps; }
    @Override public long tickCount() { return ticks; }
    @Override public void chat(String text) { chat.add(text); }
    @Override public void notify(String text) { }

    /** Advances one client tick (50 ms). */
    void tick() {
        ticks++;
        nanoTime += 50_000_000L;
    }
}
