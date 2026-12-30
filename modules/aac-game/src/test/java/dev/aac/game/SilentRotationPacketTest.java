package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SilentRotationPacketTest {
    static class Base { }

    static final class Look extends Base {
        final float yaw, pitch;
        final boolean onGround;
        Look(float yaw, float pitch, boolean onGround) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.onGround = onGround;
        }
    }

    @Test
    void buildsC05LookPacketWithServerRotation() {
        SilentRotationPacket tool = new SilentRotationPacket();
        tool.bind(Base.class, Look.class);
        assertTrue(tool.ready());
        Look look = (Look) tool.look(-42.5f, 12.25f, true);
        assertNotNull(look);
        assertEquals(-42.5f, look.yaw, 0.0f);
        assertEquals(12.25f, look.pitch, 0.0f);
        assertTrue(look.onGround);
    }

    @Test
    void rejectsUnrelatedOrMissingClasses() {
        SilentRotationPacket tool = new SilentRotationPacket();
        tool.bind(null, Look.class);
        assertFalse(tool.ready());
        assertFalse(tool.look(1f, 2f, false) != null);
    }
}
