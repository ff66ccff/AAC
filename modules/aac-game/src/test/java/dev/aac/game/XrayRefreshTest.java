package dev.aac.game;

import dev.aac.core.modules.XrayModule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XrayRefreshTest {
    static final class Client {
        Object theWorld = new Object();
        Renderer renderGlobal = new Renderer();
    }

    static final class Renderer {
        int calls;
        boolean broken;
        public void loadRenderers() {
            calls++;
            if (broken) throw new IllegalStateException();
        }
    }

    private final Client client = new Client();
    private final XrayModule xray = new XrayModule();
    private final XrayRefresh refresh = new XrayRefresh();

    private int tick() {
        refresh.update(client.theWorld, client.renderGlobal, xray.meshFilter());
        return client.renderGlobal.calls;
    }

    @Test
    void reloadsOnceForMeshChangesIncludingRestorationAndWorldSwitch() throws Exception {
        refresh.bind(Client.class, new NameResolver(NameResolver.Mode.NAMED, null));
        assertEquals(0, tick());
        xray.setEnabled(true);
        assertEquals(1, tick());
        xray.setting("opacity").setNumber(0.75);
        xray.setting("range").setNumber(128);
        assertEquals(1, tick());
        xray.setting("list").setText("iron_ore");
        assertEquals(2, tick());
        xray.setting("blacklist").setBool(true);
        assertEquals(3, tick());
        xray.setting("show_all").setBool(true);
        assertEquals(4, tick());
        xray.setting("list").setText("diamond_ore");
        assertEquals(4, tick());
        xray.setting("show_all").setBool(false);
        assertEquals(5, tick());
        client.theWorld = null;
        assertEquals(5, tick());
        client.theWorld = new Object();
        assertEquals(6, tick());
        xray.setEnabled(false);
        assertEquals(7, tick());
        assertEquals(7, tick());
    }

    @Test
    void failedTransitionDoesNotLoseDisableEvenIfInitialReloadWasPartial() throws Exception {
        refresh.bind(Client.class, new NameResolver(NameResolver.Mode.NAMED, null));
        client.renderGlobal.broken = true;
        xray.setEnabled(true);
        assertEquals(1, tick());
        client.renderGlobal.broken = false;
        xray.setEnabled(false);
        for (int i = 0; i < 20; i++) assertEquals(1, tick());
        assertEquals(2, tick());
        assertEquals(2, tick());
    }
}
