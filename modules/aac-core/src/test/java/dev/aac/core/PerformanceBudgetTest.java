package dev.aac.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.Modules;
import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

/** Loose performance smoke checks; these budgets are intended to catch order-of-magnitude regressions. */
class PerformanceBudgetTest {
    @Test
    void tickingAllRegisteredModulesStaysWithinLooseBudget() {
        ModuleManager manager = new ModuleManager();
        for (AacModule module : Modules.createAll()) {
            manager.register(module);
            module.setEnabled(true);
        }
        assertEquals(manager.all().size(), manager.enabled().size());

        GameApi fakeGame = new InactiveGame();
        for (int i = 0; i < 1000; i++) {
            manager.tick(fakeGame);
        }

        long start = System.nanoTime();
        for (int i = 0; i < 5000; i++) {
            manager.tick(fakeGame);
        }
        long elapsedNanos = System.nanoTime() - start;
        double averageMillis = elapsedNanos / 5_000_000.0D;
        System.out.println("[performance] ModuleManager.tick: 5000 calls in "
                + (elapsedNanos / 1_000_000.0D) + " ms; average " + averageMillis + " ms/call");

        // 5 ms per call is intentionally very loose; this is a smoke test, not a benchmark.
        assertTrue(averageMillis < 5.0D, "average manager.tick time was " + averageMillis + " ms");
    }

    @Test
    void hudFormattingStaysWithinLooseBudget() {
        long start = System.nanoTime();
        int outputLength = 0;
        for (int i = 0; i < 10000; i++) {
            outputLength += HudFormats.formatCoords(i + 0.25D, 64.0D, -i - 0.75D).length();
        }
        long elapsedNanos = System.nanoTime() - start;
        double elapsedMillis = elapsedNanos / 1_000_000.0D;
        System.out.println("[performance] HUD formatting: 10000 calls in " + elapsedMillis
                + " ms (output chars " + outputLength + ")");

        assertTrue(outputLength > 0, "formatted values should be consumed");
        assertTrue(elapsedMillis < 500.0D, "HUD formatting took " + elapsedMillis + " ms");
    }

    /** Reports an inactive world so enabled module callbacks cannot cause game-side effects. */
    private static final class InactiveGame implements GameApi {
        @Override public boolean inGame() { return true; }
        @Override public boolean inWorld() { return false; }
        @Override public double playerX() { return 0.0D; }
        @Override public double playerY() { return 0.0D; }
        @Override public double playerZ() { return 0.0D; }
        @Override public float yaw() { return 0.0F; }
        @Override public float pitch() { return 0.0F; }
        @Override public void setYaw(float yaw) { }
        @Override public void setPitch(float pitch) { }
        @Override public float playerHealth() { return 20.0F; }
        @Override public int playerHurtTime() { return 0; }
        @Override public boolean isSprinting() { return false; }
        @Override public void setSprinting(boolean sprinting) { }
        @Override public boolean attackKeyDown() { return false; }
        @Override public boolean useKeyDown() { return false; }
        @Override public boolean forwardKeyDown() { return false; }
        @Override public boolean jumpKeyDown() { return false; }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return 0L; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }
    }
}
