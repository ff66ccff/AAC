package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class ClickContextFilterTest {
    @Test
    void autoClickerHonorsWeaponOnlyAndBreakBlocksGates() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = new AutoClickerModule();
        m.setNanoClock(g.virtualClock);
        m.setRngForTests(new Rng(7L));
        m.setting("cps").setNumber(20.0);
        m.setting("weapon_only").setBool(true);
        m.setEnabled(true);
        g.attackKey = true;
        g.holdingWeapon = false;
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0, g.leftClicks);
        g.holdingWeapon = true;
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(g.leftClicks > 0);

        g.holdingWeapon = false;
        m.setting("weapon_only").setBool(false);
        m.setting("break_blocks").setBool(false);
        g.breakingBlock = true;
        int before = g.leftClicks;
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(before, g.leftClicks);
    }

    @Test
    void rightClickerHonorsBlockOnlyAndContainerCps() {
        FakeGame g = new FakeGame();
        RightClickerModule m = new RightClickerModule();
        m.setNanoClock(g.virtualClock);
        m.setRngForTests(new Rng(11L));
        m.setting("blocks_only").setBool(true);
        m.setting("chance").setNumber(100.0);
        m.setting("only_while_use").setBool(false);
        m.setEnabled(true);
        g.holdingBlock = false;
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0, g.rightClicks);
        g.holdingBlock = true;
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(g.rightClicks > 0);

        g.containerOpen = true;
        m.setting("inventory_cps").setNumber(1.0);
        m.setting("cps").setNumber(20.0);
        m.setting("jitter").setNumber(0.0);
        int before = g.rightClicks;
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(g.rightClicks - before <= 2,
                "inventory_cps=1 should not burst at cps=20, got " + (g.rightClicks - before));
    }
}
