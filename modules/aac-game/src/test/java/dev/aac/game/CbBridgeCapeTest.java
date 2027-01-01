package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.CapeModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CbBridgeCapeTest {
    static final class Info {
        Object locationCape;
    }

    static final class Player {
        final UUID uuid = UUID.fromString("00000000-0000-0000-0000-000000000001");

        UUID getUuid() {
            return uuid;
        }
    }

    static final class Handler {
        final Map<UUID, Info> playerInfoMap = new LinkedHashMap<UUID, Info>();
    }

    static final class Client {
        final Player thePlayer = new Player();
        final Object theWorld = new Object();
        final Handler netHandler = new Handler();

        Handler getNetHandler() {
            return netHandler;
        }
    }

    @Test
    void capeAppliesCachedTextureAndRestoresOnDisable() throws Exception {
        RootState root = RootState.get();
        CapeModule cape = (CapeModule) root.modules().get("cape");
        boolean added = false;
        if (cape == null) {
            cape = new CapeModule();
            root.modules().register(cape);
            added = true;
        }
        boolean wasEnabled = cape.isEnabled();
        String oldMode = cape.setting("mode").asModeName();
        String oldUrl = cape.setting("url").asText();
        boolean oldKeep = cape.setting("keep_existing").asBool();
        try {
            String url = "http://example.invalid/cape.png";
            cape.setting("mode").setMode("CUSTOM");
            cape.setting("url").setText(url);
            cape.setting("keep_existing").setBool(false);
            cape.setEnabled(true);

            Client client = new Client();
            Object original = new Object();
            Object replacement = new Object();
            Info info = new Info();
            info.locationCape = original;
            client.netHandler.playerInfoMap.put(client.thePlayer.uuid, info);
            CbBridge bridge = bridge(client);
            Map<String, Object> textures = textures(bridge);
            textures.put(url, replacement);

            Method apply = CbBridge.class.getDeclaredMethod("applyCape");
            apply.setAccessible(true);
            apply.invoke(bridge);
            assertEquals(replacement, info.locationCape);

            cape.setting("mode").setMode("MOJANG");
            textures.put(cape.textureUrlForPlayer(""), replacement);
            apply.invoke(bridge);
            assertEquals(replacement, info.locationCape);
            cape.setting("keep_existing").setBool(true);
            apply.invoke(bridge);
            assertEquals(original, info.locationCape);

            cape.setEnabled(false);
            apply.invoke(bridge);
            assertEquals(original, info.locationCape);
        } finally {
            cape.setEnabled(wasEnabled);
            cape.setting("mode").setMode(oldMode);
            cape.setting("url").setText(oldUrl);
            cape.setting("keep_existing").setBool(oldKeep);
            if (added) root.modules().unregister("cape");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> textures(CbBridge bridge) throws Exception {
        Field f = CbBridge.class.getDeclaredField("capeTextures");
        f.setAccessible(true);
        return (Map<String, Object>) f.get(bridge);
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "fPlayer", field(Client.class, "thePlayer"));
        set(bridge, "fWorld", field(Client.class, "theWorld"));
        Method getNet = Client.class.getDeclaredMethod("getNetHandler");
        getNet.setAccessible(true);
        set(bridge, "mGetNetHandler", getNet);
        set(bridge, "fPlayerInfoMap", field(Handler.class, "playerInfoMap"));
        set(bridge, "fLocationCape", field(Info.class, "locationCape"));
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
