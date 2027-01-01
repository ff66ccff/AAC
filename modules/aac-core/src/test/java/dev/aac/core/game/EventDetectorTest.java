package dev.aac.core.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventDetectorTest {

    private static final class Fake implements GameApi {
        boolean inGame = true;
        boolean inWorld = true;
        Object world = new Object();
        @Override public Object worldIdentity() { return world; }
        int hurtTime;
        boolean attackKey;
        boolean boom;

        @Override public boolean inGame() { if (boom) throw new RuntimeException("boom"); return inGame; }
        @Override public boolean inWorld() { return inWorld; }
        @Override public double playerX() { return 0; }
        @Override public double playerY() { return 0; }
        @Override public double playerZ() { return 0; }
        @Override public float yaw() { return 0; }
        @Override public float pitch() { return 0; }
        @Override public void setYaw(float yaw) { }
        @Override public void setPitch(float pitch) { }
        @Override public float playerHealth() { return 20; }
        @Override public int playerHurtTime() { return hurtTime; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean sprinting) { }
        @Override public boolean attackKeyDown() { return attackKey; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return 0; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }
    }

    @Test
    void worldJoinAndLeaveAreEdges() {
        EventDetector d = new EventDetector();
        Fake g = new Fake();
        g.inWorld = false;
        EventDetector.Events e = d.poll(g);
        assertFalse(e.any());
        assertFalse(d.inWorld());

        g.inWorld = true;
        e = d.poll(g);
        assertTrue(e.worldJoin);
        assertFalse(e.worldLeave);
        assertTrue(d.inWorld());

        e = d.poll(g);
        assertFalse(e.any());

        g.inWorld = false;
        e = d.poll(g);
        assertTrue(e.worldLeave);
        assertFalse(e.worldJoin);

        e = d.poll(g);
        assertFalse(e.any());
    }

    @Test
    void damageIsDetectedWhenHurtTimeIncreases() {
        EventDetector d = new EventDetector();
        Fake g = new Fake();
        d.poll(g);
        g.hurtTime = 10;
        assertTrue(d.poll(g).damaged);
        assertFalse(d.poll(g).damaged);
        g.hurtTime = 8;
        assertFalse(d.poll(g).damaged);
        g.hurtTime = 10;
        assertTrue(d.poll(g).damaged);
    }

    @Test
    void attackIsRisingEdgeOfAttackKey() {
        EventDetector d = new EventDetector();
        Fake g = new Fake();
        d.poll(g);
        g.attackKey = true;
        EventDetector.Events e = d.poll(g);
        assertTrue(e.attacked);
        assertFalse(d.poll(g).attacked);
        g.attackKey = false;
        assertFalse(d.poll(g).attacked);
        g.attackKey = true;
        assertTrue(d.poll(g).attacked);
    }

    @Test
    void stateResetsWhenLeavingWorldAndOnException() {
        EventDetector d = new EventDetector();
        Fake g = new Fake();
        d.poll(g);
        g.attackKey = true;
        g.hurtTime = 10;
        EventDetector.Events first = d.poll(g);
        assertTrue(first.attacked);
        assertTrue(first.damaged);
        g.inWorld = false;
        d.poll(g);
        g.inWorld = true;
        g.attackKey = true;
        g.hurtTime = 10;
        EventDetector.Events back = d.poll(g);
        assertTrue(back.worldJoin);
        assertTrue(back.damaged);
        assertTrue(back.attacked);

        g.boom = true;
        EventDetector.Events err = d.poll(g);
        assertTrue(err.worldLeave);
        assertFalse(d.inWorld());
        // Subsequent good poll re-joins.
        g.boom = false;
        assertTrue(d.poll(g).worldJoin);
    }

    @Test
    void seamlessWorldSwapResetsEdgesAndReportsLeaveBeforeJoin() {
        EventDetector detector = new EventDetector();
        Fake game = new Fake();
        game.attackKey = true;
        game.hurtTime = 4;
        assertTrue(detector.poll(game).worldJoin);
        assertFalse(detector.poll(game).any());
        game.world = new Object();
        EventDetector.Events swap = detector.poll(game);
        assertTrue(swap.worldLeave && swap.worldJoin);
        assertTrue(swap.attacked && swap.damaged);
        assertFalse(detector.poll(game).any());
    }

    @Test
    void nullGameAndResetAreSafe() {
        EventDetector d = new EventDetector();
        assertFalse(d.poll(null).any());
        d.reset();
        assertFalse(d.inWorld());
    }
}
