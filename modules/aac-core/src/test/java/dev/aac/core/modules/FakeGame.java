package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.inventory.InventorySlots;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.function.LongSupplier;

/**
 * Tick-driven fake {@link GameApi}. Chain setup calls on a fresh instance, then
 * change the same fixture between ticks. All time comes from the virtual clock.
 */
final class FakeGame implements GameApi {
    private static final long NANOS_PER_TICK = 50_000_000L;

    static final class Player {
        final String id;
        final double x, y, z;
        final float health;

        Player(String id, double x, double y, double z, float health) {
            this.id = Objects.requireNonNull(id);
            this.x = x;
            this.y = y;
            this.z = z;
            this.health = health;
        }
    }

    static final class Target {
        enum Kind { PLAYER, OTHER_LIVING, NON_LIVING }

        final String id;
        final Kind kind;
        final double distanceSq;
        final int hurtTime;
        final boolean facingPlayer;

        Target(String id, Kind kind, double distanceSq, int hurtTime, boolean facingPlayer) {
            this.id = Objects.requireNonNull(id);
            this.kind = Objects.requireNonNull(kind);
            this.distanceSq = distanceSq;
            this.hurtTime = hurtTime;
            this.facingPlayer = facingPlayer;
        }
    }

    static final class Item {
        final String id;
        final int count;

        Item(String id, int count) {
            if (count <= 0) throw new IllegalArgumentException("Item count must be positive");
            this.id = Objects.requireNonNull(id);
            this.count = count;
        }
    }

    static final class Effect {
        final int amplifier;
        final int remainingTicks;

        Effect(int amplifier, int remainingTicks) {
            if (amplifier < 0 || remainingTicks <= 0) throw new IllegalArgumentException("Invalid effect");
            this.amplifier = amplifier;
            this.remainingTicks = remainingTicks;
        }
    }

    static final class Event {
        final String type;
        final String payload;
        final long tick;
        final long nanoTime;

        private Event(String type, String payload, long tick, long nanoTime) {
            this.type = Objects.requireNonNull(type);
            this.payload = payload;
            this.tick = tick;
            this.nanoTime = nanoTime;
        }
    }

    private String localPlayerId;
    private double x, y, z;
    private List<Player> players = Collections.emptyList();
    private List<Target> targets = Collections.emptyList();
    private String targetId;
    private String containerId;
    private Item[] slots = new Item[0];
    private int selectedSlot;
    private final Map<String, Effect> effects = new HashMap<>();
    private final Queue<Event> events = new ArrayDeque<>();
    private final Queue<Event> networkEvents = new ArrayDeque<>();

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

    /** Clicks add nanoStepPerClick only when autoTick is on. */
    long nanoTime = 1_000_000_000L;
    long nanoStepPerClick = 0L;
    final LongSupplier virtualClock = new LongSupplier() {
        @Override
        public long getAsLong() {
            return nanoTime;
        }
    };

    FakeGame withLocalPlayer(Player player) {
        localPlayerId = player.id;
        x = player.x;
        y = player.y;
        z = player.z;
        health = player.health;
        return this;
    }

    private static <T> List<T> snapshot(T[] entries) {
        List<T> copy = new ArrayList<>(entries.length);
        for (T entry : entries) copy.add(Objects.requireNonNull(entry));
        return Collections.unmodifiableList(copy);
    }

    FakeGame withPlayers(Player... players) {
        this.players = snapshot(players);
        return this;
    }

    String localPlayerId() { return localPlayerId; }
    List<Player> players() { return players; }

    /** Selects the first target. An explicitly empty list means no current target. */
    FakeGame withTargets(Target... targets) {
        this.targets = snapshot(targets);
        return selectTarget(this.targets.isEmpty() ? null : this.targets.get(0));
    }

    String targetId() { return targetId; }
    List<Target> targets() { return targets; }

    FakeGame selectTarget(int index) {
        return selectTarget(targets.get(index));
    }

    // Copy into the original fields so tests can still adjust a single value mid-tick.
    private FakeGame selectTarget(Target target) {
        targetId = target == null ? null : target.id;
        targetIsPlayer = target != null && target.kind == Target.Kind.PLAYER;
        targetIsLiving = target != null && target.kind != Target.Kind.NON_LIVING;
        targetDistanceSq = target == null ? 0 : target.distanceSq;
        targetHurtTime = target == null ? 0 : target.hurtTime;
        targetFacingPlayer = target == null || target.facingPlayer;
        return this;
    }

    /** Opening a container starts with empty, zero-based slots. */
    FakeGame openContainer(String id, int size) {
        if (size < 0) throw new IllegalArgumentException("Negative container size");
        containerId = Objects.requireNonNull(id);
        slots = new Item[size];
        containerOpen = true;
        return this;
    }

    void closeContainer() {
        containerOpen = false;
        containerId = null;
        slots = new Item[0];
    }

    String containerId() { return containerId; }
    int slotCount() { return slots.length; }
    Item itemAt(int slot) { return slots[slot]; }

    FakeGame withItem(int slot, String id, int count) {
        slots[slot] = new Item(id, count);
        return this;
    }

    void clearSlot(int slot) { slots[slot] = null; }

    FakeGame withEffect(String id, int amplifier, int durationTicks) {
        effects.put(Objects.requireNonNull(id), new Effect(amplifier, durationTicks));
        return this;
    }

    Effect effect(String id) { return effects.get(id); }
    void removeEffect(String id) { effects.remove(id); }

    /** Both queues retain their own insertion order and capture time at enqueue. */
    FakeGame enqueueEvent(String type, String payload) {
        events.add(new Event(type, payload, ticks, nanoTime));
        return this;
    }

    FakeGame enqueueNetworkEvent(String type, String payload) {
        networkEvents.add(new Event(type, payload, ticks, nanoTime));
        return this;
    }

    Event pollEvent() { return events.poll(); }
    Event pollNetworkEvent() { return networkEvents.poll(); }

    @Override public boolean inGame() { return inGame; }
    @Override public boolean inWorld() { return inWorld; }
    @Override public double playerX() { return x; }
    @Override public double playerY() { return y; }
    @Override public double playerZ() { return z; }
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
    @Override public int selectedSlot() { return selectedSlot; }
    @Override public void setSelectedSlot(int slot) {
        if (!InventorySlots.isHotbar(slot)) throw new IllegalArgumentException("Invalid hotbar slot");
        selectedSlot = slot;
    }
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
        advanceTicks(1);
    }

    /** Advances the clock without ticking or consuming effect durations. */
    void advanceNanos(long nanos) {
        if (nanos < 0) throw new IllegalArgumentException("Negative time step");
        nanoTime = Math.addExact(nanoTime, nanos);
    }

    /** Equivalent to count calls to tick(), even for a large time step. */
    void advanceTicks(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative tick count");
        if (count == 0) return;
        long nextTick = Math.addExact(ticks, count);
        advanceNanos(count * NANOS_PER_TICK);
        ticks = nextTick;
        if (!effects.isEmpty()) {
            effects.values().removeIf(effect -> effect.remainingTicks <= count);
            effects.replaceAll((id, effect) -> new Effect(effect.amplifier, effect.remainingTicks - count));
        }
    }
}
