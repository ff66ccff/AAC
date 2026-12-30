package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.FastBreakModule;
import dev.aac.core.modules.FastPlaceModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CbBridgeFastPlaceBreakTest {
    static final class KeyBinding {
        boolean pressed;
    }

    static final class Settings {
        KeyBinding attackKey = new KeyBinding();
        KeyBinding useKey = new KeyBinding();
    }

    static final class Controller {
        int blockHitDelay;
        float curBlockDamage;
    }

    static final class HitType {
        static final Object BLOCK = new Object();
    }

    static final class Hit {
        Object kind = HitType.BLOCK;
    }

    static final class Client {
        Object thePlayer = new Object();
        Object theWorld = new Object();
        Object currentScreen;
        Settings gameSettings = new Settings();
        Controller playerController = new Controller();
        int leftClickCounter = 10;
        int rightClickDelayTimer = 4;
        int leftClicks;
        int rightClicks;
        Hit hitResult;

        void click() {
            leftClicks++;
        }

        void rightClickMouse() {
            rightClicks++;
        }
    }

    @Test
    void applyBlockDelaysClearsFastPlaceAndFastBreakDelays() throws Exception {
        RootState root = RootState.get();
        FastPlaceModule place = (FastPlaceModule) root.modules().get("fast_place");
        FastBreakModule mine = (FastBreakModule) root.modules().get("fastbreak");
        boolean placeAdded = false;
        boolean mineAdded = false;
        if (place == null) {
            place = new FastPlaceModule();
            root.modules().register(place);
            placeAdded = true;
        }
        if (mine == null) {
            mine = new FastBreakModule();
            root.modules().register(mine);
            mineAdded = true;
        }
        boolean placeWas = place.isEnabled();
        boolean mineWas = mine.isEnabled();
        boolean blocksOnly = place.setting("blocks_only").asBool();
        try {
            place.setting("blocks_only").setBool(false);
            place.setEnabled(true);
            mine.setEnabled(true);

            Client client = new Client();
            CbBridge bridge = bridge(client);
            client.gameSettings.useKey.pressed = true;
            client.gameSettings.attackKey.pressed = true;
            client.rightClickDelayTimer = 4;
            client.playerController.blockHitDelay = 3;
            set(bridge, "fHitResult", Client.class.getDeclaredField("hitResult"));
            client.hitResult = new Hit();
            set(bridge, "fHitKind", Hit.class.getDeclaredField("kind"));
            set(bridge, "fBlockHit", HitType.class.getDeclaredField("BLOCK"));
            set(bridge, "lastRightClickTick", -1L);
            set(bridge, "lastLeftClickTick", -1L);

            invoke(bridge, "applyBlockDelays");
            assertEquals(0, client.rightClickDelayTimer);
            assertEquals(0, client.playerController.blockHitDelay);
        } finally {
            place.setEnabled(placeWas);
            place.setting("blocks_only").setBool(blocksOnly);
            mine.setEnabled(mineWas);
            if (placeAdded) root.modules().unregister("fast_place");
            if (mineAdded) root.modules().unregister("fastbreak");
        }
    }

    @Test
    void fastPlaceHonorsMinHoldAndStartDelayWithClock() throws Exception {
        RootState root = RootState.get();
        FastPlaceModule place = (FastPlaceModule) root.modules().get("fast_place");
        boolean added = false;
        if (place == null) {
            place = new FastPlaceModule();
            root.modules().register(place);
            added = true;
        }
        boolean wasEnabled = place.isEnabled();
        boolean blocksOnly = place.setting("blocks_only").asBool();
        double minHold = place.setting("min_hold_time").asNumber();
        double startDelay = place.setting("start_delay").asNumber();
        try {
            place.setting("blocks_only").setBool(false);
            place.setting("min_hold_time").setNumber(500.0);
            place.setting("start_delay").setNumber(1000.0);
            place.setEnabled(true);
            Client client = new Client();
            long[] now = {1_000_000_000L};
            CbBridge bridge = bridge(client);
            set(bridge, "nanoClock", (java.util.function.LongSupplier) () -> now[0]);
            client.gameSettings.useKey.pressed = true;
            client.rightClickDelayTimer = 4;
            set(bridge, "fHitResult", Client.class.getDeclaredField("hitResult"));
            client.hitResult = new Hit();
            set(bridge, "fHitKind", Hit.class.getDeclaredField("kind"));
            set(bridge, "fBlockHit", HitType.class.getDeclaredField("BLOCK"));
            set(bridge, "lastRightClickTick", -1L);

            invoke(bridge, "applyBlockDelays");
            assertEquals(4, client.rightClickDelayTimer);
            now[0] += 600_000_000L;
            invoke(bridge, "applyBlockDelays");
            assertEquals(4, client.rightClickDelayTimer);
            now[0] += 600_000_000L;
            invoke(bridge, "applyBlockDelays");
            assertEquals(0, client.rightClickDelayTimer);
        } finally {
            place.setEnabled(wasEnabled);
            place.setting("blocks_only").setBool(blocksOnly);
            place.setting("min_hold_time").setNumber(minHold);
            place.setting("start_delay").setNumber(startDelay);
            if (added) root.modules().unregister("fast_place");
        }
    }

    @Test
    void fastBreakAppliesBreakDamageProgress() throws Exception {
        RootState root = RootState.get();
        FastBreakModule mine = (FastBreakModule) root.modules().get("fastbreak");
        boolean added = false;
        if (mine == null) {
            mine = new FastBreakModule();
            root.modules().register(mine);
            added = true;
        }
        boolean was = mine.isEnabled();
        double wasDamage = mine.setting("break_damage").asNumber();
        try {
            mine.setting("break_damage").setNumber(0.8);
            mine.setEnabled(true);
            Client client = new Client();
            client.playerController.blockHitDelay = 3;
            client.playerController.curBlockDamage = 0.2f;
            client.gameSettings.attackKey.pressed = true;
            CbBridge bridge = bridge(client);
            set(bridge, "fCurBlockDamage", Controller.class.getDeclaredField("curBlockDamage"));
            set(bridge, "fHitResult", Client.class.getDeclaredField("hitResult"));
            client.hitResult = new Hit();
            set(bridge, "fHitKind", Hit.class.getDeclaredField("kind"));
            set(bridge, "fBlockHit", HitType.class.getDeclaredField("BLOCK"));
            set(bridge, "lastLeftClickTick", -1L);
            invoke(bridge, "applyBlockDelays");
            assertEquals(0, client.playerController.blockHitDelay);
            assertEquals(0.8f, client.playerController.curBlockDamage, 1.0e-5f);
        } finally {
            mine.setEnabled(was);
            mine.setting("break_damage").setNumber(wasDamage);
            if (added) root.modules().unregister("fastbreak");
        }
    }

    @Test
    void clicksClearVanillaDelayCounters() throws Exception {
        Client client = new Client();
        CbBridge bridge = bridge(client);
        set(bridge, "mClickMouse", Client.class.getDeclaredMethod("click"));
        set(bridge, "mRightClickMouse", Client.class.getDeclaredMethod("rightClickMouse"));
        set(bridge, "fLeftClickCounter", Client.class.getDeclaredField("leftClickCounter"));
        set(bridge, "fRightClickDelayTimer", Client.class.getDeclaredField("rightClickDelayTimer"));
        client.leftClickCounter = 10;
        client.rightClickDelayTimer = 4;

        bridge.leftClick();
        bridge.rightClick();
        assertEquals(0, client.leftClickCounter);
        assertEquals(0, client.rightClickDelayTimer);
        assertEquals(1, client.leftClicks);
        assertEquals(1, client.rightClicks);
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
        set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
        set(bridge, "fScreen", Client.class.getDeclaredField("currentScreen"));
        set(bridge, "fSettings", Client.class.getDeclaredField("gameSettings"));
        set(bridge, "fController", Client.class.getDeclaredField("playerController"));
        set(bridge, "fLeftClickCounter", Client.class.getDeclaredField("leftClickCounter"));
        set(bridge, "fRightClickDelayTimer", Client.class.getDeclaredField("rightClickDelayTimer"));
        set(bridge, "fBlockHitDelay", Controller.class.getDeclaredField("blockHitDelay"));
        set(bridge, "fPressed", KeyBinding.class.getDeclaredField("pressed"));
        set(bridge, "fUseKey", Settings.class.getDeclaredField("useKey"));
        set(bridge, "fAttackKey", Settings.class.getDeclaredField("attackKey"));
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
