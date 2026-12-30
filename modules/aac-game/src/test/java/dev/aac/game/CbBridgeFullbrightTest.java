package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.FullbrightModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeFullbrightTest {
    static final class Settings {
        float gamma = 1.0f;
    }

    static final class Client {
        Settings gameSettings = new Settings();
    }

    @Test
    void fullbrightWritesGammaAndRestoresOnDisable() throws Exception {
        RootState root = RootState.get();
        boolean added = root.modules().get("fullbright") == null;
        FullbrightModule module = new FullbrightModule();
        if (added) root.modules().register(module);
        else module = (FullbrightModule) root.modules().get("fullbright");
        boolean wasEnabled = module.isEnabled();
        double oldGamma = module.setting("gamma").asNumber();
        try {
            module.setting("gamma").setNumber(10.0);
            module.setting("restore_gamma").setBool(true);
            module.setEnabled(true);
            CbBridge bridge = new CbBridge();
            Client client = new Client();
            set(bridge, "minecraft", client);
            set(bridge, "fSettings", Client.class.getDeclaredField("gameSettings"));
            Field gammaField = Settings.class.getDeclaredField("gamma");
            gammaField.setAccessible(true);
            set(bridge, "fGammaSetting", gammaField);
            set(bridge, "gammaBound", true);
            Method apply = CbBridge.class.getDeclaredMethod("applyFullbright");
            apply.setAccessible(true);

            apply.invoke(bridge);
            assertEquals(10.0f, client.gameSettings.gamma, 0.001f);
            module.setEnabled(false);
            apply.invoke(bridge);
            assertEquals(1.0f, client.gameSettings.gamma, 0.001f);
            module.setEnabled(true);
            apply.invoke(bridge);
            assertTrue(client.gameSettings.gamma > 1.0f);
            assertFalse(client.gameSettings.gamma == 1.0f);
        } finally {
            module.setEnabled(wasEnabled);
            module.setting("gamma").setNumber(oldGamma);
            if (added) root.modules().unregister("fullbright");
        }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
