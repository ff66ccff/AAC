package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.TimerModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CbBridgeTimerTest {
    static final class Timer {
        float timerSpeed = 1.0f;
    }

    static final class Client {
        Object thePlayer = new Object();
        Object theWorld = new Object();
        Timer timer = new Timer();
    }

    @Test
    void timerSpeedFollowsModuleAndResetsOnDisable() throws Exception {
        RootState root = RootState.get();
        TimerModule timer = (TimerModule) root.modules().get("timer");
        boolean added = false;
        if (timer == null) {
            timer = new TimerModule();
            root.modules().register(timer);
            added = true;
        }
        boolean wasEnabled = timer.isEnabled();
        int oldMode = timer.setting("mode").asMode();
        double oldSpeed = timer.setting("speed").asNumber();
        try {
            timer.setting("mode").setMode(1);
            timer.setting("speed").setNumber(2.0);
            timer.setEnabled(true);
            Client client = new Client();
            CbBridge bridge = bridge(client);
            invoke(bridge, "applyWorldTweaks");
            assertEquals(2.0f, client.timer.timerSpeed, 0.001f);

            timer.setEnabled(false);
            invoke(bridge, "applyWorldTweaks");
            assertEquals(1.0f, client.timer.timerSpeed, 0.001f);
        } finally {
            timer.setEnabled(wasEnabled);
            timer.setting("mode").setMode(oldMode);
            timer.setting("speed").setNumber(oldSpeed);
            if (added) root.modules().unregister("timer");
        }
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
        set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
        set(bridge, "fTimer", Client.class.getDeclaredField("timer"));
        set(bridge, "fTimerSpeed", Timer.class.getDeclaredField("timerSpeed"));
        return bridge;
    }

    private static void invoke(Object target, String name) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(target);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
