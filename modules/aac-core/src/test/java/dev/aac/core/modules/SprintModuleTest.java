package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SprintModuleTest {
    @Test
    void disabledModuleNeverSprints() {
        SprintModule m = new SprintModule();
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        m.onTick(g);
        assertFalse(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void enabledModuleSprintsWhenMovingForward() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        m.onTick(g);
        assertTrue(g.sprinting);
        assertEquals(1, g.sprintSetCalls);
    }

    @Test
    void noForwardKeyMeansNoSprintInLegitMode() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = false;
        m.onTick(g);
        assertFalse(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void alreadySprintingDoesNotSpamSetSprinting() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        g.sprinting = true;
        for (int i = 0; i < 20; i++) {
            m.onTick(g);
        }
        assertEquals(0, g.sprintSetCalls);
        assertTrue(g.sprinting);
    }

    @Test
    void sprintRequestsCountOnlyWhenNotSprinting() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        m.onTick(g);
        m.onTick(g);
        assertEquals(1, g.sprintSetCalls);
        assertEquals(1, m.sprintRequests());
    }

    @Test
    void alwaysModeKeepsSprintingWithoutForwardWhenOnlyForwardIsOff() {
        SprintModule m = new SprintModule();
        m.setting("mode").setMode("ALWAYS");
        m.setting("only_forward").setBool(false);
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        m.onTick(g);
        assertTrue(g.sprinting);
    }

    @Test
    void alwaysModeRespectsOnlyForward() {
        SprintModule m = new SprintModule();
        m.setting("mode").setMode("ALWAYS");
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        m.onTick(g);
        assertFalse(g.sprinting);
        g.forwardKey = true;
        m.onTick(g);
        assertTrue(g.sprinting);
    }

    @Test
    void keepOnSlowRetainsSprintWhileAlreadySprinting() {
        SprintModule m = new SprintModule();
        m.setting("keep_on_slow").setBool(true);
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = false;
        g.sprinting = true;
        m.onTick(g);
        assertEquals(0, g.sprintSetCalls);
        g.sprinting = false;
        m.onTick(g);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void worldLeaveResetsInternalState() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        m.onTick(g);
        assertEquals(1, m.sprintRequests());
        m.onWorldLeave(g);
        assertEquals(0, m.sprintRequests());
    }

    @Test
    void disablingStopsSprintingCalls() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        m.onTick(g);
        m.setEnabled(false);
        g.sprinting = false;
        m.onTick(g);
        assertFalse(g.sprinting);
        assertEquals(1, g.sprintSetCalls);
    }

    @Test
    void notInWorldDoesNothing() {
        SprintModule m = new SprintModule();
        m.setEnabled(true);
        FakeGame g = new FakeGame();
        g.forwardKey = true;
        g.inWorld = false;
        m.onTick(g);
        assertFalse(g.sprinting);
    }
}
