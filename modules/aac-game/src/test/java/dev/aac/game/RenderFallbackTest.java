package dev.aac.game;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FreeLookModule;
import dev.aac.core.modules.InventoryBlurModule;
import dev.aac.core.modules.RearviewModule;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RenderFallbackTest {
    private final ModuleManager modules = new ModuleManager();
    private final CameraKeys keys = new CameraKeys();
    private final FreeCamModule free = new FreeCamModule();
    private final FreeLookModule look = new FreeLookModule();
    private final RearviewModule rear = new RearviewModule();
    private final Set<Integer> down = new HashSet<>();
    private final GameApi game = (GameApi) Proxy.newProxyInstance(GameApi.class.getClassLoader(),
            new Class<?>[]{GameApi.class}, (proxy, method, args) -> {
                if ("containerOpen".equals(method.getName())) return true;
                if ("yaw".equals(method.getName()) || "pitch".equals(method.getName())) return 0f;
                throw new AssertionError(method);
            });

    RenderFallbackTest() {
        int key = 20;
        for (AacModule module : new AacModule[]{free, rear, look}) {
            modules.register(module);
            module.setKeybind(key++);
            module.setEnabled(true);
        }
    }

    private void poll(boolean allowed) {
        keys.poll(modules, game, 54, allowed, down::contains);
    }

    @Test
    void losingFocusAndRebindingRequireNewPhysicalPressEvenForToggle() {
        look.setting("mode").setMode("TOGGLE");
        down.add(22);
        poll(true);
        assertTrue(look.isActive());
        poll(false);
        assertFalse(look.isActive());
        poll(true);
        assertFalse(look.isActive());
        down.clear();
        poll(true);
        down.add(22);
        poll(true);
        assertTrue(look.isActive());
        look.setKeybind(54);
        poll(true);
        assertFalse(look.isActive());
        down.add(20);
        poll(false);
        poll(true);
        assertFalse(free.isActive());
    }

    @Test
    void cameraPriorityCancelsLowerModesAndDoesNotReplayTheirHeldKeys() {
        down.add(22);
        poll(true);
        assertTrue(look.isActive());
        down.add(21);
        poll(true);
        assertTrue(rear.isActive());
        assertFalse(look.isActive());
        down.add(20);
        poll(true);
        assertTrue(free.isActive());
        assertFalse(rear.isActive());
        down.remove(20);
        poll(true);
        assertFalse(free.isActive());
        assertFalse(rear.isActive());
        assertFalse(look.isActive());
    }

    @Test
    void cbUsesContainerIdentityWhenClassNamesAreUnavailableAndFallbackRespectsMode() {
        Object screen = new Object();
        assertFalse(OverlayRenderer.inventoryScreen(null, null, true, game));
        assertFalse(OverlayRenderer.inventoryScreen(screen, null, false, game));
        assertFalse(OverlayRenderer.inventoryScreen(screen, null, true, null));
        assertTrue(OverlayRenderer.inventoryScreen(screen, null, true, game));
        InventoryBlurModule blur = new InventoryBlurModule();
        blur.setting("color").setColor(0xFF123456);
        assertEquals(0, OverlayRenderer.inventoryOverlayArgb(blur));
        blur.setEnabled(true);
        blur.setting("opacity").setNumber(0.8);
        assertEquals(0x66123456, OverlayRenderer.inventoryOverlayArgb(blur));
        blur.setting("mode").setMode("DIM");
        assertEquals(0xCC123456, OverlayRenderer.inventoryOverlayArgb(blur));
    }

    static class Input {
        public float moveForward = 1, moveStrafe = -1;
        public boolean jump = true, sneak = true;
        public boolean unrelated = true;
    }

    @Test
    void detachedMovementClearsOnlyMappedFieldsAndSkipsMissingBindings() throws Exception {
        CameraKeys.Movement gate = new CameraKeys.Movement();
        Input input = new Input();
        gate.bind(Input.class, new NameResolver(NameResolver.Mode.NAMED, null));
        gate.clear(input);
        assertEquals(0, input.moveForward);
        assertEquals(0, input.moveStrafe);
        assertFalse(input.jump);
        assertFalse(input.sneak);
        assertTrue(input.unrelated);
        assertThrows(NoSuchFieldException.class,
                () -> gate.bind(Object.class, new NameResolver(NameResolver.Mode.NAMED, null)));
        input.moveForward = 1;
        gate.clear(input);
        assertEquals(1, input.moveForward);
    }

    public static class Buffer {
        static int allocated, deleted, failAt;
        public int texture;
        public Buffer(int width, int height, boolean depth) {
            texture = ++allocated;
        }
        public void setFilter(int filter) {
            if (texture == failAt) throw new IllegalStateException();
        }
        public void delete() { deleted++; }
    }

    @Test
    void partialBlurAllocationReleasesNewBuffersAndKeepsLastWorkingSize() throws Exception {
        Buffer.allocated = Buffer.deleted = Buffer.failAt = 0;
        OverlayRenderer overlay = new OverlayRenderer(null, Object.class, getClass().getClassLoader(), null, null);
        Class<?> renderer = OverlayRenderer.class;
        BridgeTestFixture.field(renderer, "ctFramebuffer").set(overlay,
                Buffer.class.getConstructor(int.class, int.class, boolean.class));
        BridgeTestFixture.field(renderer, "mFbSetFilter").set(overlay, Buffer.class.getMethod("setFilter", int.class));
        BridgeTestFixture.field(renderer, "mFbDelete").set(overlay, Buffer.class.getMethod("delete"));
        BridgeTestFixture.field(renderer, "fFbTexture").set(overlay, Buffer.class.getField("texture"));
        java.lang.reflect.Method buffers = renderer.getDeclaredMethod("ensureBlurBuffers",
                int.class, int.class, int.class);
        buffers.setAccessible(true);
        assertEquals(true, buffers.invoke(overlay, 800, 600, 2));
        Buffer.failAt = 4;
        assertEquals(false, buffers.invoke(overlay, 1024, 768, 3));
        assertEquals(2, Buffer.deleted);
        assertEquals(true, buffers.invoke(overlay, 800, 600, 2));
        assertEquals(4, Buffer.allocated);
        assertEquals(true, buffers.invoke(overlay, 1024, 768, 3));
        assertEquals(4, Buffer.deleted);
    }
}
