package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SilentAuraModelTest {

    @Test
    void picksNearestTargetAmongVisibleCandidates() {
        SilentAuraModel.Target far = new SilentAuraModel.Target("far", 0.0, 0.0, 5.0, 20.0, true);
        SilentAuraModel.Target near = new SilentAuraModel.Target("near", 0.0, 0.0, 3.0, 20.0, false);

        SilentAuraModel.Target result = SilentAuraModel.pick(
                new SilentAuraModel.Target[] { far, near }, 0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 30.0);

        assertSame(near, result);
    }

    @Test
    void filtersTargetsOutsideViewAngle() {
        SilentAuraModel.Target target = new SilentAuraModel.Target("side", 3.0, 0.0, 4.0, 20.0, true);

        assertNull(SilentAuraModel.pick(
                new SilentAuraModel.Target[] { target }, 0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 30.0));
        assertSame(target, SilentAuraModel.pick(
                new SilentAuraModel.Target[] { target }, 0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 40.0));
    }

    @Test
    void returnsNullForNullOrEmptyCandidates() {
        assertNull(SilentAuraModel.pick(null, 0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 30.0));
        assertNull(SilentAuraModel.pick(new SilentAuraModel.Target[0],
                0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 30.0));
    }

    @Test
    void returnsNullForNonPositiveRangeOrFov() {
        SilentAuraModel.Target target = new SilentAuraModel.Target("front", 0.0, 0.0, 2.0, 20.0, true);

        assertNull(SilentAuraModel.pick(
                new SilentAuraModel.Target[] { target }, 0.0, 0.0, 0.0, 0.0f, 0.0f, 0.0, 30.0));
        assertNull(SilentAuraModel.pick(
                new SilentAuraModel.Target[] { target }, 0.0, 0.0, 0.0, 0.0f, 0.0f, 10.0, 0.0));
    }

    @Test
    void shouldAttackRequiresTargetPositiveDistanceAndRange() {
        SilentAuraModel.Target target = new SilentAuraModel.Target("front", 0.0, 0.0, 2.0, 20.0, true);

        assertTrue(SilentAuraModel.shouldAttack(target, 2.0, 2.0));
        assertFalse(SilentAuraModel.shouldAttack(null, 2.0, 2.0));
        assertFalse(SilentAuraModel.shouldAttack(target, 0.0, 2.0));
        assertFalse(SilentAuraModel.shouldAttack(target, 3.0, 2.0));
    }
}
