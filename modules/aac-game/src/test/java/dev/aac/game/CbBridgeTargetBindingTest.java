package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

class CbBridgeTargetBindingTest {
    static class Entity {
        double x, y, z;
        String name;
        Entity passenger;

        String f_() { return name; }
    }

    static class Living extends Entity {
        float health;

        float getHealth() { return health; }
    }

    static class Client {
        Living player = new Living();
        Object world = new Object();
    }

    static class Result {
        private Entity IllIIlIlIlllIllIlIlllIlll;

        Result(Entity hit) { this.IllIIlIlIlllIllIlIlllIlll = hit; }
    }

    static class ExactClient extends Client {
        Result decoy = new Result(new Entity());
        private Result IlIIllIIlllIlllIllllllIlI;
    }

    static class GenericClient extends Client {
        Object mouseOver;
    }

    static class OtherResult {
        private Living hit;
    }

    enum HitKind { MISS, BLOCK, ENTITY }

    static class DetailedResult extends OtherResult {
        HitKind kind = HitKind.ENTITY;
    }

    @Test
    void bindsExactPairEvenWhenNullAndNeverFallsThroughToDecoy() throws Exception {
        ExactClient mc = new ExactClient();
        CbBridge bridge = bridgeFor(mc);
        assertEmpty(bridge);
        Object binding = bridgeField("targetBinding").get(bridge);
        assertNotNull(binding);

        mc.IlIIllIIlllIlllIllllllIlI = new Result(new Entity());
        assertTrue(bridge.hasTarget());
        mc.IlIIllIIlllIlllIllllllIlI.IllIIlIlIlllIllIlIlllIlll = mc.player;
        assertEmpty(bridge);
        mc.IlIIllIIlllIlllIllllllIlI.IllIIlIlIlllIllIlIlllIlll = null;
        assertEmpty(bridge);
        mc.IlIIllIIlllIlllIllllllIlI = null;
        assertEmpty(bridge);
        assertSame(binding, bridgeField("targetBinding").get(bridge));
    }

    @Test
    void waitsForPlayerAndWorldAndDropsStaleTargetOnExit() throws Exception {
        ExactClient mc = new ExactClient();
        mc.IlIIllIIlllIlllIllllllIlI = new Result(new Entity());
        CbBridge bridge = bridgeFor(mc);
        mc.player = null;
        assertEmpty(bridge);
        mc.player = new Living();
        mc.world = null;
        assertEmpty(bridge);
        assertNull(bridgeField("targetBinding").get(bridge));
        mc.world = new Object();
        assertTrue(bridge.hasTarget());
        mc.world = null;
        assertEmpty(bridge);
    }

    @Test
    void readsLiveNameHealthAndThreeDimensionalDistanceAcrossTargets() throws Exception {
        GenericClient mc = new GenericClient();
        mc.player.x = 10;
        mc.player.y = 64;
        mc.player.z = -7;
        Living target = new Living();
        target.name = "Alex";
        target.x = 12;
        target.y = 61;
        target.z = -1;
        target.health = 12.5f;
        mc.mouseOver = new Result(target);
        CbBridge bridge = bridgeFor(mc);
        assertTrue(bridge.hasTarget());
        assertEquals("Alex", bridge.targetName());
        assertEquals(12.5, bridge.targetHealth());
        assertEquals(7.0, bridge.targetDistance());

        target.health = 0;
        assertEquals(0.0, bridge.targetHealth());
        mc.mouseOver = new Result(new Entity());
        assertTrue(bridge.hasTarget());
        assertEquals("", bridge.targetName());
        assertEquals(-1.0, bridge.targetHealth());
        mc.mouseOver = new Object();
        assertEmpty(bridge);
    }

    @Test
    void retriesWhenRuntimeResultAppearsAndHandlesGetterFailures() throws Exception {
        GenericClient mc = new GenericClient();
        CbBridge bridge = bridgeFor(mc);
        assertEmpty(bridge);
        mc.mouseOver = new Result(new Living() {
            @Override String f_() { throw new IllegalStateException(); }
            @Override float getHealth() { throw new IllegalStateException(); }
        });
        // Advance past the retry delay without sleeping in the test.
        bridgeField("nextTargetScan").setLong(bridge, 0L);
        assertTrue(bridge.hasTarget());
        assertEquals("", bridge.targetName());
        assertEquals(-1.0, bridge.targetHealth());
    }

    @Test
    void findsInheritedSubtypeFieldOnRuntimeClassAndPrefersHitKindEnum() throws Exception {
        class WithDecoy extends GenericClient {
            Result unrelated = new Result(new Entity());
        }
        WithDecoy mc = new WithDecoy();
        OtherResult hit = new DetailedResult();
        hit.hit = new Living();
        hit.hit.name = "Steve";
        mc.mouseOver = hit;
        assertEquals("Steve", bridgeFor(mc).targetName());
    }

    @Test
    void scansDeclaredTypeBeforeFirstResultAndIgnoresStaticFields() throws Exception {
        class TypedClient extends Client {
            OtherResult result;
            StaticOnly unrelated = new StaticOnly();
        }
        TypedClient mc = new TypedClient();
        CbBridge bridge = bridgeFor(mc);
        assertEmpty(bridge);
        assertNotNull(bridgeField("targetBinding").get(bridge));
        mc.result = new OtherResult();
        mc.result.hit = new Living();
        assertTrue(bridge.hasTarget());
    }

    static class StaticOnly {
        static Result result = new Result(new Entity());
        static Entity hit = new Entity();
        String text = "ignored";
        int counter;
    }

    @Test
    void returnsEmptyForNullMissingOrAmbiguousCandidates() throws Exception {
        assertEmpty(new CbBridge());
        assertNull(CbBridge.findTargetBinding(null, Entity.class));
        assertNull(CbBridge.findTargetBinding(new ExactClient(), null));
        assertNull(CbBridge.findTargetBinding(new StaticOnly(), Entity.class));
        GenericClient mc = new GenericClient();
        mc.player.passenger = new Entity();
        assertEmpty(bridgeFor(mc));
        class Ambiguous extends Client {
            Result first = new Result(new Entity());
            Result second = new Result(new Entity());
        }
        assertEmpty(bridgeFor(new Ambiguous()));
    }

    private static void assertEmpty(CbBridge bridge) {
        assertFalse(bridge.hasTarget());
        assertEquals("", bridge.targetName());
        assertEquals(-1.0, bridge.targetHealth());
        assertEquals(0.0, bridge.targetDistance());
    }

    private static CbBridge bridgeFor(Client mc) throws Exception {
        CbBridge bridge = new CbBridge();
        bridgeField("minecraft").set(bridge, mc);
        bridgeField("entityType").set(bridge, Entity.class);
        bridgeField("fWorld").set(bridge, Client.class.getDeclaredField("world"));
        bridgeField("fPlayer").set(bridge, Client.class.getDeclaredField("player"));
        bridgeField("fPosX").set(bridge, Entity.class.getDeclaredField("x"));
        bridgeField("fPosY").set(bridge, Entity.class.getDeclaredField("y"));
        bridgeField("fPosZ").set(bridge, Entity.class.getDeclaredField("z"));
        bridgeField("mGetEntityName").set(bridge, Entity.class.getDeclaredMethod("f_"));
        bridgeField("mHealthGetter").set(bridge, Living.class.getDeclaredMethod("getHealth"));
        return bridge;
    }

    private static Field bridgeField(String name) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
