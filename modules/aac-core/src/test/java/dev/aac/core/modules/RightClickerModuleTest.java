package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class RightClickerModuleTest {
    private RightClickerModule enabled(FakeGame game, long seed) {
        RightClickerModule module = new RightClickerModule();
        module.setNanoClock(game.virtualClock);
        module.setRngForTests(new Rng(seed));
        module.setEnabled(true);
        return module;
    }

    @Test
    void onlyClicksWhenUseKeyIsHeldByDefault() {
        FakeGame game = new FakeGame();
        RightClickerModule module = enabled(game, 3L);
        for (int i = 0; i < 40; i++) {
            game.tick();
            module.onTick(game);
        }
        assertEquals(0, game.rightClicks);
    }

    @Test
    void holdingUseForTwoSecondsAtTenCpsClicksAboutTwentyTimes() {
        FakeGame game = new FakeGame();
        RightClickerModule module = enabled(game, 41L);
        game.useKey = true;
        for (int i = 0; i < 40; i++) {
            game.tick();
            module.onTick(game);
        }
        assertTrue(game.rightClicks >= 15 && game.rightClicks <= 25,
                "expected 15..25 clicks, got " + game.rightClicks);
    }

    @Test
    void disabledModuleProducesNoClicks() {
        FakeGame game = new FakeGame();
        RightClickerModule module = new RightClickerModule();
        module.setNanoClock(game.virtualClock);
        module.setRngForTests(new Rng(7L));
        game.useKey = true;
        for (int i = 0; i < 40; i++) {
            game.tick();
            module.onTick(game);
        }
        assertEquals(0, game.rightClicks);
    }

    @Test
    void chanceZeroNeverSendsClicks() {
        FakeGame game = new FakeGame();
        RightClickerModule module = enabled(game, 9L);
        module.setting("chance").setNumber(0.0);
        module.setting("only_while_use").setBool(false);
        for (int i = 0; i < 40; i++) {
            game.tick();
            module.onTick(game);
        }
        assertEquals(0, game.rightClicks);
    }

    @Test
    void catchesUpAtMostTwoClicksPerTick() {
        FakeGame game = new FakeGame();
        RightClickerModule module = enabled(game, 13L);
        module.setting("only_while_use").setBool(false);
        module.onTick(game);
        game.nanoTime += 1_000_000_000L;
        module.onTick(game);
        assertEquals(2, game.rightClicks);
    }
}
