package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class CbBridgeWorldBindingTest {

    @Test
    void retriesBindingAfterWorldIsInitiallyUnavailableAndUsesInheritedExactField() throws Exception {
        CbBridge bridge = new CbBridge();
        FakeMinecraft minecraft = new FakeMinecraft();
        set(bridge, "minecraft", minecraft);
        set(bridge, "n", CbNames.V_2026_11_0);
        set(bridge, "fWorld", FakeMinecraft.class.getDeclaredField("IllIIIIIIllllIlIIIIIllIIl"));

        bindWorld(bridge);
        assertNull(get(bridge, "fWorldEntities"));

        minecraft.IllIIIIIIllllIlIIIIIllIIl = new FakeWorld();
        bindWorld(bridge);

        Field bound = (Field) get(bridge, "fWorldEntities");
        assertSame(FakeWorldBase.class, bound.getDeclaringClass());
        assertEquals("IlIIIIIlIIlIllIIIIllIIIll", bound.getName());
        assertEquals(0, ((List<?>) bound.get(minecraft.IllIIIIIIllllIlIIIIIllIIl)).size());
    }

    @Test
    void prefersExactInheritedEntityListOverEarlierNonemptyEntityList() throws Exception {
        CbBridge bridge = new CbBridge();
        FakeMinecraft minecraft = new FakeMinecraft();
        FakeWorld world = new FakeWorld();
        world.aDecoy = Collections.singletonList(new FakeEntity());
        minecraft.IllIIIIIIllllIlIIIIIllIIl = world;
        set(bridge, "minecraft", minecraft);
        set(bridge, "n", CbNames.V_2026_11_0);
        set(bridge, "fWorld", FakeMinecraft.class.getDeclaredField("IllIIIIIIllllIlIIIIIllIIl"));

        bindWorld(bridge);

        Field bound = (Field) get(bridge, "fWorldEntities");
        assertEquals("IlIIIIIlIIlIllIIIIllIIIll", bound.getName());
        assertEquals(0, ((List<?>) bound.get(world)).size());
    }

    private static void bindWorld(CbBridge bridge) throws Exception {
        Method method = CbBridge.class.getDeclaredMethod("ensureWorld");
        method.setAccessible(true);
        method.invoke(bridge);
    }

    private static Object get(Object target, String name) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    public static final class FakeMinecraft {
        public FakeWorld IllIIIIIIllllIlIIIIIllIIl;
    }

    public static class FakeWorldBase {
        public List<Object> IlIIIIIlIIlIllIIIIllIIIll = Collections.emptyList();
    }

    public static final class FakeWorld extends FakeWorldBase {
        public List<FakeEntity> aDecoy;
    }

    public static final class FakeEntity {
        public double IlIIIlIlIIlllIllIlIIIIllI = 4.5;
    }
}
