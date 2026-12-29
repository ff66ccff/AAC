package dev.aac.core.modules.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class ClickDelayModelTest {
    @Test
    void firstClickIsImmediatelyAvailable() {
        ClickDelayModel model = new ClickDelayModel();

        assertTrue(model.canClick(10L));
        assertEquals(0, model.clicksUntilNext(10L));
        assertTrue(model.onClick(10L));
    }

    @Test
    void enforcesTheSelectedCooldownAndAcceptsClickAtItsEnd() {
        ClickDelayModel model = new ClickDelayModel();
        model.setRange(8, 8);
        model.setRngForTests(new Rng(1L));
        assertTrue(model.onClick(1_000_000_000L));

        assertFalse(model.canClick(1_399_999_999L));
        assertEquals(1, model.clicksUntilNext(1_399_999_999L));
        assertFalse(model.onClick(1_399_999_999L));
        assertTrue(model.canClick(1_400_000_000L));
        assertTrue(model.onClick(1_400_000_000L));
    }

    @Test
    void resetMakesTheNextClickImmediatelyAvailable() {
        ClickDelayModel model = new ClickDelayModel();
        assertTrue(model.onClick(100L));

        model.reset();

        assertTrue(model.canClick(101L));
        assertEquals(0, model.clicksUntilNext(101L));
        assertTrue(model.onClick(101L));
    }

    @Test
    void rangeClampsAndSwapsBounds() {
        ClickDelayModel model = new ClickDelayModel();

        model.setRange(-4, 42);
        assertEquals(1, model.min());
        assertEquals(30, model.max());

        model.setRange(19, 5);
        assertEquals(5, model.min());
        assertEquals(19, model.max());
    }
}
