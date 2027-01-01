package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FreeLookModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CbBridgeCameraTest {
    static class Ent {
        double posX, posY, posZ;
        double prevPosX, prevPosY, prevPosZ;
        float yaw, pitch;
        float prevYaw, prevPitch;
    }

    static final class Player extends Ent {
        int messages;
        void send(String ignored) { messages++; }

        UUID getUuid() {
            return UUID.fromString("00000000-0000-0000-0000-000000000001");
        }
    }

    static final class FakeWorld {
    }

    static final class Camera extends Ent {
        Camera(FakeWorld world, Object profile) {
            prevPosX = posX = 0.0;
        }
    }

    static final class Client {
        final Player thePlayer = new Player();
        final FakeWorld theWorld = new FakeWorld();
        Object renderViewEntity = thePlayer;
        int clicks;
        void click() { clicks++; }
    }

    static final class CameraModuleState {
    }

    @Test
    void freeCamMovesRenderViewEntityAndRestoresIt() throws Exception {
        RootState root = RootState.get();
        FreeCamModule freeCam = (FreeCamModule) root.modules().get("freecam");
        boolean added = false;
        if (freeCam == null) {
            freeCam = new FreeCamModule();
            root.modules().register(freeCam);
            added = true;
        }
        boolean wasEnabled = freeCam.isEnabled();
        try {
            freeCam.setEnabled(true);
            freeCam.onKey(true);
            Client client = new Client();
            client.thePlayer.posX = 10.0;
            client.thePlayer.posY = 64.0;
            client.thePlayer.posZ = 20.0;
            CbBridge bridge = bridge(client);
            update(bridge, true);

            assertSame(camera(client, bridge), client.renderViewEntity);
            Camera cam = camera(client, bridge);
            assertEquals(10.0, cam.posX, 0.001);
            assertEquals(64.0, cam.posY, 0.001);
            assertEquals(20.0, cam.posZ, 0.001);
            assertEquals(10.0, cam.prevPosX, 0.001);

            Method end = CbBridge.class.getDeclaredMethod("endCameraFrame");
            end.setAccessible(true);
            end.invoke(bridge);
            assertSame(client.thePlayer, client.renderViewEntity);
        } finally {
            freeCam.onKey(false);
            freeCam.setEnabled(wasEnabled);
            if (added) root.modules().unregister("freecam");
        }
    }

    @Test
    void freeCamGatesBridgeInputUntilReleased() throws Exception {
        RootState root = RootState.get();
        dev.aac.core.state.AacModule previous = root.modules().get("freecam");
        boolean menu = OverlayRenderer.menuOpen;
        FreeCamModule camera = new FreeCamModule();
        try {
            OverlayRenderer.menuOpen = false;
            root.modules().unregister("freecam");
            root.modules().register(camera);
            Client client = new Client();
            CbBridge bridge = bridge(client);
            set(bridge, "mClickMouse", Client.class.getDeclaredMethod("click"));
            set(bridge, "mRightClickMouse", Client.class.getDeclaredMethod("click"));
            set(bridge, "chatBound", true);
            set(bridge, "mChatSend", Player.class.getDeclaredMethod("send", String.class));
            camera.setEnabled(true);
            camera.onKey(true);
            camera.setting("allow_interact").setBool(false);
            camera.setting("allow_chatting").setBool(false);
            bridge.leftClick();
            bridge.rightClick();
            bridge.sendChat("test");
            assertEquals(0, client.clicks);
            assertEquals(0, client.thePlayer.messages);
            camera.setting("allow_interact").setBool(true);
            camera.setting("allow_placing").setBool(false);
            bridge.rightClick();
            assertEquals(0, client.clicks);
            camera.onKey(false);
            bridge.rightClick();
            bridge.leftClick();
            bridge.sendChat("test");
            assertEquals(2, client.clicks);
            assertEquals(1, client.thePlayer.messages);
        } finally {
            root.modules().unregister("freecam");
            if (previous != null) root.modules().register(previous);
            OverlayRenderer.menuOpen = menu;
        }
    }

    @Test
    void freeLookUsesTemporaryViewAndResetsPlayerRotation() throws Exception {
        RootState root = RootState.get();
        FreeLookModule freeLook = (FreeLookModule) root.modules().get("freelook");
        boolean added = false;
        if (freeLook == null) {
            freeLook = new FreeLookModule();
            root.modules().register(freeLook);
            added = true;
        }
        boolean wasEnabled = freeLook.isEnabled();
        try {
            freeLook.setEnabled(true);
            Client client = new Client();
            CbBridge bridge = bridge(client);
            freeLook.onKey(true, bridge);
            update(bridge, false);
            client.thePlayer.yaw = 30.0f;
            client.thePlayer.pitch = 10.0f;
            update(bridge, true);

            Camera cam = camera(client, bridge);
            assertSame(cam, client.renderViewEntity);
            assertEquals(30.0f, cam.yaw, 0.01f);
            assertEquals(10.0f, cam.pitch, 0.01f);
            assertEquals(0.0f, client.thePlayer.yaw, 0.01f);
            assertEquals(0.0f, client.thePlayer.pitch, 0.01f);

            freeLook.onKey(false, bridge);
            update(bridge, false);
            assertSame(client.thePlayer, client.renderViewEntity);
        } finally {
            freeLook.setEnabled(wasEnabled);
            if (added) root.modules().unregister("freelook");
        }
    }

    private static Camera camera(Client client, CbBridge bridge) throws Exception {
        Field f = CbBridge.class.getDeclaredField("cameraEntity");
        f.setAccessible(true);
        Object value = f.get(bridge);
        return (Camera) value;
    }

    private static void update(CbBridge bridge, boolean frame) throws Exception {
        Method m = CbBridge.class.getDeclaredMethod("updateCameraFeatures", boolean.class);
        m.setAccessible(true);
        m.invoke(bridge, Boolean.valueOf(frame));
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "fPlayer", field(Client.class, "thePlayer"));
        set(bridge, "fWorld", field(Client.class, "theWorld"));
        set(bridge, "fRenderViewEntity", field(Client.class, "renderViewEntity"));
        set(bridge, "fPosX", field(Ent.class, "posX"));
        set(bridge, "fPosY", field(Ent.class, "posY"));
        set(bridge, "fPosZ", field(Ent.class, "posZ"));
        set(bridge, "fPrevPosX", field(Ent.class, "prevPosX"));
        set(bridge, "fPrevPosY", field(Ent.class, "prevPosY"));
        set(bridge, "fPrevPosZ", field(Ent.class, "prevPosZ"));
        set(bridge, "fYaw", field(Ent.class, "yaw"));
        set(bridge, "fPitch", field(Ent.class, "pitch"));
        set(bridge, "fPrevRotationYaw", field(Ent.class, "prevYaw"));
        set(bridge, "fPrevRotationPitch", field(Ent.class, "prevPitch"));
        java.lang.reflect.Constructor<?> ctor = Camera.class.getDeclaredConstructor(FakeWorld.class, Object.class);
        ctor.setAccessible(true);
        set(bridge, "ctCameraEntity", ctor);
        Camera camera = new Camera(client.theWorld, new Object());
        set(bridge, "cameraEntity", camera);
        set(bridge, "cameraEntityWorld", client.theWorld);
        return bridge;
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
