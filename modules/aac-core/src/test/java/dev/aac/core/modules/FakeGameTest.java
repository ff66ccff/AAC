package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.FakeGame.Event;
import dev.aac.core.modules.FakeGame.Player;
import dev.aac.core.modules.FakeGame.Target;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FakeGameTest {
    @Test
    void configuresLocalPlayerAndTakesOrderedSnapshotsOfBothLists() {
        Player first = new Player("first", 1, 2, 3, 12);
        Player second = new Player("second", 4, 5, 6, 16);
        Player[] players = {first, second};
        Target target = new Target(second.id, Target.Kind.PLAYER, 9, 2, false);
        Target[] targets = {target};
        FakeGame game = new FakeGame()
                .withLocalPlayer(new Player("local", -2.5, 3, 1, 18))
                .withPlayers(players)
                .withTargets(targets);
        GameApi api = game;

        players[0] = second;
        targets[0] = null;
        assertEquals("local", game.localPlayerId());
        assertEquals(-2.5, api.playerX());
        assertEquals(3, api.playerY());
        assertEquals(1, api.playerZ());
        assertEquals(18, api.playerHealth());
        assertEquals(Arrays.asList(first, second), game.players());
        assertEquals(target, game.targets().get(0));
        assertThrows(UnsupportedOperationException.class, () -> game.players().clear());
        assertThrows(UnsupportedOperationException.class, () -> game.targets().clear());
    }

    @Test
    void selectionUpdatesGameApiAndStillAllowsDirectFieldChanges() {
        FakeGame game = new FakeGame();
        assertTrue(game.targetIsLiving());
        game.withTargets(new Target("first", Target.Kind.PLAYER, 4, 3, false),
                new Target("second", Target.Kind.OTHER_LIVING, 9, 0, true),
                new Target("third", Target.Kind.NON_LIVING, 16, 0, true));
        assertEquals("first", game.targetId());
        assertTrue(game.targetIsPlayer());
        assertTrue(game.targetIsLiving());
        assertEquals(4, game.targetDistanceSq());
        assertEquals(3, game.targetHurtTime());
        assertFalse(game.targetFacingPlayer(90));
        game.targetHurtTime = 1;
        assertEquals(1, game.targetHurtTime());

        game.selectTarget(1);
        assertEquals("second", game.targetId());
        assertFalse(game.targetIsPlayer());
        assertTrue(game.targetIsLiving());
        assertEquals(9, game.targetDistanceSq());
        assertEquals(0, game.targetHurtTime());
        assertTrue(game.targetFacingPlayer(90));
        game.selectTarget(2);
        assertFalse(game.targetIsLiving());

        game.selectTarget(0).withTargets();
        assertNull(game.targetId());
        assertFalse(game.targetIsLiving());
        assertFalse(game.targetIsPlayer());
        assertEquals(0, game.targetDistanceSq());
        assertEquals(0, game.targetHurtTime());
        assertTrue(game.targetFacingPlayer(90));
        assertThrows(IndexOutOfBoundsException.class, () -> game.selectTarget(0));
    }

    @Test
    void containerSlotsResetOnReplacementAndCloseIndependentlyOfHotbarSelection() {
        FakeGame game = new FakeGame().openContainer("first", 3)
                .withItem(0, "a", 1).withItem(2, "b", 5);
        game.setSelectedSlot(8);
        assertTrue(game.containerOpen());
        assertEquals("first", game.containerId());
        assertEquals(3, game.slotCount());
        assertEquals("a", game.itemAt(0).id);
        assertNull(game.itemAt(1));
        assertEquals(5, game.itemAt(2).count);
        game.clearSlot(0);
        assertNull(game.itemAt(0));
        game.openContainer("second", 3);
        assertNull(game.itemAt(2));
        game.closeContainer();
        assertFalse(game.containerOpen());
        assertNull(game.containerId());
        assertEquals(0, game.slotCount());
        assertEquals(8, game.selectedSlot());
    }

    @Test
    void invalidSlotAndItemChangesLeaveExistingContentsIntact() {
        FakeGame game = new FakeGame().openContainer("box", 1).withItem(0, "a", 2);
        assertThrows(IllegalArgumentException.class, () -> game.openContainer("other", -1));
        assertThrows(IndexOutOfBoundsException.class, () -> game.withItem(1, "b", 1));
        assertThrows(IndexOutOfBoundsException.class, () -> game.itemAt(-1));
        assertThrows(IllegalArgumentException.class, () -> game.withItem(0, "b", 0));
        assertThrows(IllegalArgumentException.class, () -> game.setSelectedSlot(9));
        assertEquals(0, game.selectedSlot());
        assertEquals("box", game.containerId());
        assertEquals("a", game.itemAt(0).id);
    }

    @Test
    void effectsExpireByTickAndCanBeReplacedOrRemovedEarly() {
        FakeGame game = new FakeGame().withEffect("a", 0, 2).withEffect("b", 1, 5);
        game.advanceNanos(100_000_000L);
        assertEquals(2, game.effect("a").remainingTicks);
        game.tick();
        assertEquals(1, game.effect("a").remainingTicks);
        game.tick();
        assertNull(game.effect("a"));
        assertEquals(3, game.effect("b").remainingTicks);
        game.withEffect("b", 2, 6);
        assertEquals(2, game.effect("b").amplifier);
        assertEquals(6, game.effect("b").remainingTicks);
        game.removeEffect("b");
        assertNull(game.effect("b"));
        assertThrows(IllegalArgumentException.class, () -> game.withEffect("a", 1, 0));
    }

    @Test
    void queuesKeepIndependentOrderAndRecordEnqueueTime() {
        FakeGame game = new FakeGame().enqueueEvent("update", "first")
                .enqueueNetworkEvent("inbound", "a");
        game.advanceTicks(2);
        game.advanceNanos(7);
        game.enqueueNetworkEvent("outbound", "b").enqueueEvent("update", "second");
        game.tick();

        Event first = game.pollEvent();
        assertEquals("update", first.type);
        assertEquals("first", first.payload);
        assertEquals(0, first.tick);
        assertEquals(1_000_000_000L, first.nanoTime);
        assertEquals("second", game.pollEvent().payload);
        assertNull(game.pollEvent());
        assertEquals("a", game.pollNetworkEvent().payload);
        Event last = game.pollNetworkEvent();
        assertEquals("outbound", last.type);
        assertEquals("b", last.payload);
        assertEquals(2, last.tick);
        assertEquals(1_100_000_007L, last.nanoTime);
        assertNull(game.pollNetworkEvent());
    }

    @Test
    void bulkAdvanceMatchesSingleTicksIncludingEffectExpiry() {
        FakeGame bulk = new FakeGame().withEffect("short", 1, 2).withEffect("long", 0, 51);
        FakeGame single = new FakeGame().withEffect("short", 1, 2).withEffect("long", 0, 51);
        bulk.advanceTicks(50);
        for (int i = 0; i < 50; i++) single.tick();
        assertEquals(50, bulk.tickCount());
        assertEquals(single.tickCount(), bulk.tickCount());
        assertEquals(3_500_000_000L, bulk.virtualClock.getAsLong());
        assertEquals(single.virtualClock.getAsLong(), bulk.virtualClock.getAsLong());
        assertNull(bulk.effect("short"));
        assertEquals(single.effect("long").remainingTicks, bulk.effect("long").remainingTicks);
    }

    @Test
    void manualTimeAndLegacyClickStepsShareOneClock() {
        FakeGame game = new FakeGame();
        game.nanoStepPerClick = 10;
        game.leftClick();
        game.autoTick = false;
        game.advanceNanos(5);
        game.leftClick();
        assertEquals(Arrays.asList(1_000_000_000L, 1_000_000_015L), game.clickTimes);
        assertEquals(1_000_000_015L, game.virtualClock.getAsLong());
        assertEquals(0, game.tickCount());
        game.tick();
        assertEquals(1_050_000_015L, game.virtualClock.getAsLong());
    }

    @Test
    void zeroNegativeAndOverflowingStepsNeverPartiallyAdvance() {
        FakeGame game = new FakeGame().withEffect("a", 0, 1);
        game.nanoTime = Long.MAX_VALUE;
        game.advanceTicks(0);
        game.advanceNanos(0);
        assertThrows(IllegalArgumentException.class, () -> game.advanceTicks(-1));
        assertThrows(IllegalArgumentException.class, () -> game.advanceNanos(-1));
        assertThrows(ArithmeticException.class, game::tick);
        assertEquals(0, game.tickCount());
        assertEquals(Long.MAX_VALUE, game.virtualClock.getAsLong());
        assertEquals(1, game.effect("a").remainingTicks);
    }
}
