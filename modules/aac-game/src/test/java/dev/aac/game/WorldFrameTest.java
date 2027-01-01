package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.BlockEspModule;
import dev.aac.core.modules.ChamsModule;
import dev.aac.core.modules.HitColorModule;
import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.RenderMath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

import static org.junit.jupiter.api.Assertions.*;

class WorldFrameTest extends BridgeTestFixture {
    public static class Gl {
        static class State implements Cloneable {
            boolean depth = true, writes = true, texture = true, blend;
            float width = 3, size = 4;
            float[] color = {0.1f, 0.2f, 0.3f, 1};
            int front = 0x1B02, back = 0x1B01, src = 1, dst = 0;
            State copy() throws CloneNotSupportedException { return (State) clone(); }
        }
        static State current;
        static final Deque<State> stack = new ArrayDeque<>();
        static int vertices, ends;
        static boolean primitive, failBlend, failVertex, failFront, failColor;
        static double[] first;
        static final float[] view = CameraMath.viewMatrix(0, 1.62, 0, 0, 0);
        static final float[] projection = CameraMath.perspective(90, 4f / 3f, 0.05f, 1000);

        public static void glPushAttrib(int mask) throws CloneNotSupportedException {
            stack.push(current);
            current = current.copy();
        }
        public static void glPopAttrib() { current = stack.pop(); }
        public static void glGetFloat(int key, FloatBuffer out) {
            if (key == 0x0B21) out.put(0, current.width);
            else out.put(key == 0x0B00 ? current.color : key == 0x0BA6 ? view : projection);
        }
        public static void glGetInteger(int key, IntBuffer out) {
            out.put(0, current.front);
            out.put(1, current.back);
        }
        public static void glPolygonMode(int face, int mode) {
            if (face == 0x0404 && failFront) {
                failFront = false;
                throw new IllegalStateException();
            }
            if (face != 0x0405) current.front = mode;
            if (face != 0x0404) current.back = mode;
        }
        public static boolean glIsEnabled(int key) { return current.texture; }
        public static void glDisable(int key) { set(key, false); }
        public static void glEnable(int key) { set(key, true); }
        private static void set(int key, boolean value) {
            if (key == 0x0DE1) current.texture = value;
            if (key == 0x0B71) current.depth = value;
            if (key == 0x0BE2) current.blend = value;
        }
        public static void glDepthMask(boolean value) { current.writes = value; }
        public static void glDepthFunc(int func) { }
        public static void glBlendFunc(int src, int dst) {
            current.src = src;
            current.dst = dst;
            if (failBlend) throw new IllegalStateException();
        }
        public static void glColor4f(float r, float g, float b, float a) {
            if (failColor) {
                failColor = false;
                throw new IllegalStateException();
            }
            current.color = new float[]{r, g, b, a};
        }
        public static void glLineWidth(float w) { current.width = w; }
        public static void glPointSize(float size) { current.size = size; }
        public static void glBegin(int mode) { primitive = true; }
        public static void glEnd() { primitive = false; ends++; }
        public static void glVertex3d(double x, double y, double z) {
            if (failVertex) throw new IllegalStateException();
            if (vertices++ == 0) first = new double[]{x, y, z};
        }
    }

    private WorldGl gl;

    @BeforeEach
    void initGl() throws Exception {
        Gl.current = new Gl.State();
        Gl.stack.clear();
        Gl.failBlend = Gl.failVertex = Gl.failFront = Gl.failColor = Gl.primitive = false;
        Gl.vertices = Gl.ends = 0;
        Gl.first = null;
        gl = new WorldGl(Gl.class);
    }

    @AfterEach
    void clean() {
        WorldFrame.discard();
        assertTrue(Gl.stack.isEmpty());
        assertFalse(Gl.primitive);
    }

    @Test
    void setupFailureAndMidPrimitiveFailureStillRestoreDepthWritesAndBlend() {
        Gl.State original = Gl.current;
        Gl.failBlend = true;
        assertFalse(gl.begin());
        assertSame(original, Gl.current);
        Gl.failBlend = false;
        assertTrue(gl.begin());
        assertFalse(gl.begin());
        assertFalse(Gl.current.writes);
        assertFalse(Gl.current.texture);
        assertTrue(Gl.current.blend);
        assertEquals(0x0302, Gl.current.src);
        gl.depthTest(true);
        assertTrue(Gl.current.depth);
        Gl.failVertex = true;
        gl.box(0, 0, 0, 1, 1, 1, -1, true, true, 2);
        gl.polyline(new double[]{0, 0, 0, 0, 1, 0}, -1, 2);
        gl.points(new double[]{1, 2, 3}, -1, 6);
        assertFalse(Gl.primitive);
        assertEquals(3, Gl.ends);
        gl.end();
        gl.end();
        assertSame(original, Gl.current);
    }

    static class Client { View renderViewEntity = new View(); }
    static class View {
        double lastTickPosX = 19999999, posX = 20000001;
        double lastTickPosY = 63, posY = 65;
        double lastTickPosZ = -20000001, posZ = -19999999;
    }

    @Test
    void deferredVerticesAndHudShareInterpolatedOriginMatrixAndVisibleItem() throws Exception {
        Client client = new Client();
        WorldFrame.Origin origin = new WorldFrame.Origin(Client.class, new NameResolver(NameResolver.Mode.NAMED, null));
        double[] position = origin.read(client, 0.5f);
        assertArrayEquals(new double[]{20000000, 64, -20000000}, position);
        assertNull(origin.read(client, Float.NaN));
        ItemEspModule items = new ItemEspModule();
        items.setEnabled(true);
        items.setting("limit").setNumber(1);
        items.setting("through_walls").setBool(false);
        RootState.get().modules().register(items);
        int[] reads = {0};
        HudSource hud = (HudSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HudSource.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "eyeX": return 20000001.0;
                        case "eyeY": return 66.62;
                        case "eyeZ": return -19999999.0;
                        case "itemTargets":
                            reads[0]++;
                            return Arrays.asList(
                                    EspTarget.item(20000001, 65, -20000005, "Behind", "diamond", 1, true),
                                    EspTarget.item(20000001, 65, -19999995, "Hidden", "diamond", 1, false),
                                    EspTarget.item(20000000, 65, -19999992, "Diamond", "diamond", 1, true));
                        default: throw new AssertionError(method);
                    }
                });
        CoreBridge.setAdapter(new CoreBridge.Adapter() {
            public void tick(Object client) { }
            public void install(Object client) { }
            public void onWorldRender(Object renderer) {
                if (!gl.begin()) return;
                WorldMarkers.draw(gl, hud, hud.eyeX(), hud.eyeY(), hud.eyeZ(), items, null, null);
                gl.end();
            }
        });
        WorldFrame.prepare(client);
        assertEquals(0, Gl.vertices);
        WorldFrame.submit(hud, position);
        assertArrayEquals(new double[]{-0.125, 1, 7.875}, Gl.first, 1e-7);
        OverlayRenderer.EspMarker marker = OverlayRenderer.itemStorageMarkers(hud, RootState.get().modules(),
                800, 600).get(0);
        assertEquals(1, reads[0]);
        RenderMath.Projected corner = RenderMath.project(new RenderMath.Vec3(Gl.first[0], Gl.first[1], Gl.first[2]),
                Gl.view, Gl.projection, 0, 0, 800, 600);
        assertEquals(corner.screenX, marker.x + marker.width, 0.001);
        assertEquals(corner.screenY, marker.y + marker.height, 0.001);
        WorldFrame.prepare(null);
        assertNull(WorldFrame.forSource(hud));
    }

    @Test
    void largeBlockCoordinatesUseDoubleSubtractionAndLatestRecord() {
        VanillaBridge records = new VanillaBridge();
        class Pos { int x = 20000000, y = 64, z = -19999992; }
        HudSource hud = (HudSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HudSource.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "blockRecords": return records.blockRecords();
                        case "eyeX": return 20000000.25;
                        case "eyeY": return 64.5;
                        case "eyeZ": return -19999999.5;
                        case "cameraYaw": case "cameraPitch": return 0f;
                        case "fovDegrees": return 90f;
                        default: throw new AssertionError(method);
                    }
                });
        BlockEspModule blocks = new BlockEspModule();
        RootState.get().modules().register(blocks);
        blocks.setEnabled(true);
        blocks.setting("list").setText("stone");
        records.onRenderBlock("minecraft:stone");
        records.onRenderBlockPos(new Pos());
        assertEquals(390.625f, OverlayRenderer.blockMarkers(hud, RootState.get().modules(), 800, 600).get(0).x, 0.001);
        records.onRenderBlock("minecraft:dirt");
        records.onRenderBlockPos(new Pos());
        assertTrue(OverlayRenderer.blockMarkers(hud, RootState.get().modules(), 800, 600).isEmpty());
    }

    static class Living { int hurtTime; }

    @Test
    void translucentOutlineKeepsItsGeometryWhileHurtTintOverridesColor() throws Exception {
        Living player = new Living();
        ChamsModule chams = new ChamsModule();
        chams.setEnabled(true);
        chams.setting("outline").setBool(true);
        chams.setting("outline_width").setNumber(4);
        chams.setting("opacity").setNumber(0.5);
        HitColorModule hit = new HitColorModule();
        hit.setEnabled(true);
        EntityTint tint = new EntityTint();
        tint.bindGl(Gl.class);
        tint.bindLiving(Living.class, Living.class.getDeclaredField("hurtTime"));
        CbChamsPass pass = new CbChamsPass(Gl.class);
        Gl.State original = Gl.current;
        for (int ticks : new int[]{0, 8}) {
            player.hurtTime = ticks;
            tint.begin(player, chams, hit);
            pass.enter(player, chams, hit.colorFor(ticks > 0));
            tint.applyCurrent();
            assertEquals(0x1B01, Gl.current.front);
            assertEquals(4, Gl.current.width);
            if (ticks == 0) {
                assertTrue(Gl.current.blend);
                assertEquals(128f / 255, Gl.current.color[3], 0.001);
            } else {
                assertArrayEquals(new float[]{1, 170f / 255, 0, 1}, Gl.current.color, 0.001f);
            }
            pass.exit(player);
            tint.finish(player);
            assertSame(original, Gl.current);
        }
        tint.begin(player, null, hit);
        tint.applyCurrent();
        assertEquals(1, Gl.current.color[0]);
        tint.finish(player);
        assertSame(original, Gl.current);
    }

    @Test
    void cbUnwindContinuesAfterFaultsInInnerRestore() throws Exception {
        CbChamsPass pass = new CbChamsPass(Gl.class);
        ChamsModule chams = new ChamsModule();
        chams.setEnabled(true);
        chams.setting("outline").setBool(true);
        float[] color = Gl.current.color;
        pass.enter(new Object(), chams, -1);
        pass.enter(new Object(), chams, -1);
        Gl.failFront = Gl.failColor = true;
        pass.unwind();
        assertArrayEquals(color, Gl.current.color);
        assertTrue(Gl.current.texture);
        assertEquals(3, Gl.current.width);
        assertEquals(0x1B02, Gl.current.front);
        assertEquals(0x1B01, Gl.current.back);
    }
}
