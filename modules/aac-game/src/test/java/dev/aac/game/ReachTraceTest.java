package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReachTraceTest {
    static final class Entity {
        final double posX, posY, posZ;
        final float width, height;

        Entity(double x, double y, double z) {
            this.posX = x;
            this.posY = y;
            this.posZ = z;
            this.width = 0.6f;
            this.height = 1.8f;
        }
    }

    private static Field field(String name) throws Exception {
        Field f = Entity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    @Test
    void extendsRayToRandomReachAndRejectsBeyondIt() throws Exception {
        Entity self = new Entity(0.0, 0.0, 0.0);
        Entity near = new Entity(0.0, 0.0, 3.4);
        List<Object> entities = new ArrayList<Object>();
        entities.add(self);
        entities.add(near);
        Field px = field("posX"), py = field("posY"), pz = field("posZ");
        Field width = field("width"), height = field("height");

        ReachTrace.Hit hit = ReachTrace.trace(entities, self, null, px, py, pz, width, height,
                0.0, 1.62, 0.0, 0.0, 0.0, 1.0, 4.0, 0.6, 0.1, null);
        assertNotNull(hit);
        assertEquals(near, hit.entity);
        assertEquals(3.0, hit.distance, 1e-5);

        ReachTrace.Hit miss = ReachTrace.trace(entities, self, null, px, py, pz, width, height,
                0.0, 1.62, 0.0, 0.0, 0.0, 1.0, 2.9, 0.6, 0.1, null);
        assertNull(miss);
    }

    @Test
    void picksNearestEntityAlongRay() throws Exception {
        Entity self = new Entity(0.0, 0.0, 0.0);
        Entity far = new Entity(0.0, 0.0, 4.0);
        Entity close = new Entity(0.0, 0.0, 2.5);
        List<Object> entities = new ArrayList<Object>();
        entities.add(far);
        entities.add(close);
        Field px = field("posX"), py = field("posY"), pz = field("posZ");
        Field width = field("width"), height = field("height");
        ReachTrace.Hit hit = ReachTrace.trace(entities, self, null, px, py, pz, width, height,
                0.0, 1.62, 0.0, 0.0, 0.0, 1.0, 3.8, 0.6, 0.1, null);
        assertNotNull(hit);
        assertEquals(close, hit.entity);
    }
}
