package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.AntiDebuffModule;
import dev.aac.core.modules.hud.PotionStatusModel;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgePotionHudTest {
    static final class Effect {
        final int id;
        final int duration;
        final int amplifier;

        Effect(int id, int duration, int amplifier) {
            this.id = id;
            this.duration = duration;
            this.amplifier = amplifier;
        }

        int IllIIlIIlIllIlIllIlIIlIIl() { return id; }

        int IllIIlllIllllllIIIllIlIll() { return duration; }

        int IlIIIIIIIIllllllIIlIllIll() { return amplifier; }
    }

    static final class Player {
        Map<Integer, Effect> IlllIIIllIlIIllIIllllIlIl = new LinkedHashMap<Integer, Effect>();
    }

    static final class Client {
        Player thePlayer = new Player();
        Object theWorld = new Object();
    }

    @Test
    void antiDebuffHideModeFiltersNegativeHudEffects() throws Exception {
        RootState root = RootState.get();
        AntiDebuffModule anti = (AntiDebuffModule) root.modules().get("anti_debuff");
        boolean added = false;
        if (anti == null) {
            anti = new AntiDebuffModule();
            root.modules().register(anti);
            added = true;
        }
        boolean wasEnabled = anti.isEnabled();
        try {
            anti.setEnabled(true);
            Client client = new Client();
            client.thePlayer.IlllIIIllIlIIllIIllllIlIl.put(2, new Effect(2, 400, 0));
            client.thePlayer.IlllIIIllIlIIllIIllllIlIl.put(5, new Effect(5, 400, 0));
            client.thePlayer.IlllIIIllIlIIllIIllllIlIl.put(1, new Effect(1, 400, 0));
            CbBridge bridge = bridge(client);

            PotionStatusModel model = new PotionStatusModel();
            bridge.fillPotions(model);
            List<String> lines = model.lines(false);
            assertTrue(hasPrefix(lines, "Strength"));
            assertTrue(hasPrefix(lines, "Speed"));
            assertFalse(hasPrefix(lines, "Slowness"));

            anti.setEnabled(false);
            model.clear();
            bridge.fillPotions(model);
            assertTrue(hasPrefix(model.lines(false), "Slowness"));
        } finally {
            anti.setEnabled(wasEnabled);
            if (added) root.modules().unregister("anti_debuff");
        }
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
        set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
        return bridge;
    }

    private static boolean hasPrefix(List<String> lines, String prefix) {
        for (String line : lines) if (line.startsWith(prefix)) return true;
        return false;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
