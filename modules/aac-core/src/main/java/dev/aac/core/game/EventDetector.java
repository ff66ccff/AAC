package dev.aac.core.game;

/**
 * Derives world and combat edge events from the per-tick {@link GameApi} snapshot. The
 * 1.8.9 bridge does not hook attack/damage call sites directly; instead it polls state once
 * per client tick and this detector reports transitions:
 *
 * <ul>
 *   <li>{@code inWorld} changing false->true / true->false -> worldJoin / worldLeave</li>
 *   <li>{@code playerHurtTime()} increasing -> damaged</li>
 *   <li>{@code attackKeyDown()} rising edge -> attacked</li>
 * </ul>
 *
 * <p>The returned {@link Events} object is reused between ticks to avoid per-tick allocation;
 * callers must read its fields before the next {@link #poll(GameApi)} call.</p>
 */
public final class EventDetector {
    /** Mutable per-tick result; fields are valid until the next {@link #poll(GameApi)}. */
    public static final class Events {
        public boolean worldJoin;
        public boolean worldLeave;
        public boolean damaged;
        public boolean attacked;

        public boolean any() {
            return worldJoin || worldLeave || damaged || attacked;
        }

        void clear() {
            worldJoin = false;
            worldLeave = false;
            damaged = false;
            attacked = false;
        }
    }

    private final Events events = new Events();
    private boolean inWorld;
    private Object world;
    private int lastHurtTime;
    private boolean lastAttackDown;

    /** Returns the shared result object updated for the current tick. */
    public Events poll(GameApi game) {
        events.clear();
        if (game == null) return events;
        Object current = null;
        try {
            if (game.inGame() && game.inWorld()) current = game.worldIdentity();
        } catch (RuntimeException | LinkageError | AssertionError ignored) {
        }
        boolean active = current != null;
        if (current != world) {
            events.worldLeave = inWorld;
            events.worldJoin = active;
            inWorld = active;
            world = current;
            lastHurtTime = 0;
            lastAttackDown = false;
        }
        if (active) {
            try {
                int hurt = game.playerHurtTime();
                if (hurt > lastHurtTime) events.damaged = true;
                lastHurtTime = hurt;
                boolean attack = game.attackKeyDown();
                if (attack && !lastAttackDown) events.attacked = true;
                lastAttackDown = attack;
            } catch (RuntimeException | LinkageError | AssertionError ignored) {
                lastHurtTime = 0;
                lastAttackDown = false;
            }
        } else {
            lastHurtTime = 0;
            lastAttackDown = false;
        }
        return events;
    }

    /** Whether the last poll considered the player to be in a world. */
    public boolean inWorld() {
        return inWorld;
    }

    /** Clears all remembered state without emitting events. */
    public void reset() {
        inWorld = false;
        world = null;
        lastHurtTime = 0;
        lastAttackDown = false;
        events.clear();
    }
}
