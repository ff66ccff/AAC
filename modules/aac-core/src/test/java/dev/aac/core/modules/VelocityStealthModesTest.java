package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class VelocityStealthModesTest {
    @Test
    void cancelReverseAndJumpModesShapeMotionLikeRavenXd() {
        VelocityModule module = new VelocityModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.setting("horizontal").setNumber(100.0);
        module.setting("vertical").setNumber(100.0);

        module.setting("mode").setMode("CANCEL");
        assertArrayEquals(new double[] {0.0, 0.0, 0.0}, module.modify(0.4, -0.3, 0.36), 1e-9);

        module.setting("mode").setMode("REVERSE");
        assertArrayEquals(new double[] {-0.4, 0.3, 0.36}, module.modify(0.4, -0.3, 0.36), 1e-9);

        module.setting("mode").setMode("JUMP");
        module.setting("jump_chance").setNumber(100.0);
        assertTrue(module.shouldModify(game));
        assertArrayEquals(new double[] {0.4, -0.3, 0.0}, module.modify(0.4, -0.3, 0.36), 1e-9);
    }
}
