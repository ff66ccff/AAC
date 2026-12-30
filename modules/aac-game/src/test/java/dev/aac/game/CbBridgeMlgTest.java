package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.MLGModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeMlgTest {
    static final class Pos {
        final int x, y, z;

        Pos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        int IlIIIIIIIlIIIlIlIIIlIIllI() { return x; }

        int IlIlllIIIIIIlllIllIlIIIll() { return y; }

        int IlIllllIllIIIIIIIlllIlIlI() { return z; }
    }

    static final class HitType {
        static final Object BLOCK = new Object();
    }

    static final class Hit {
        final Object type = HitType.BLOCK;
        final Pos pos = new Pos(4, 60, 7);

        Pos IlIIIllllIIlIlIllIllllIII() { return pos; }
    }

    static final class Stack {
        int size = 1;
        Object item;
    }

    static final class Item {
        static int getId(Item item) { return 326; }
    }

    static final class Inventory {
        int currentItem = 3;
        Object[] main = new Object[36];
    }

    static final class Player {
        boolean onGround;
        float fallDistance = 5.0f;
        double motionY = -0.6;
        double posX = 4.5;
        double posY = 65.0;
        double posZ = 7.5;
        float rotationPitch;
        Inventory inventory = new Inventory();
    }

    static final class Client {
        Player thePlayer = new Player();
        Object theWorld = new Object();
        Object currentScreen;
        Hit hitResult;
        int rightClickDelayTimer = 4;
        int rightClicks;

        void rightClickMouse() {
            rightClicks++;
        }
    }

    @Test
    void mlgSwitchesToWaterBucketPlacesAndRestoresSlot() throws Exception {
        RootState root = RootState.get();
        MLGModule mlg = (MLGModule) root.modules().get("mlg");
        boolean added = false;
        if (mlg == null) {
            mlg = new MLGModule();
            root.modules().register(mlg);
            added = true;
        }
        boolean wasEnabled = mlg.isEnabled();
        try {
            mlg.setEnabled(true);
            mlg.setting("auto_switch").setBool(true);
            Client client = new Client();
            Stack bucket = new Stack();
            bucket.item = new Item();
            client.thePlayer.inventory.main[5] = bucket;
            client.hitResult = new Hit();
            CbBridge bridge = bridge(client);

            assertTrue(invoke(bridge, "applyMLG", true));
            assertEquals(1, client.rightClicks);
            assertEquals(0, client.rightClickDelayTimer);
            assertEquals(3, client.thePlayer.inventory.currentItem);
        } finally {
            mlg.setEnabled(wasEnabled);
            if (added) root.modules().unregister("mlg");
        }
    }

    @Test
    void mlgRequiresAutoSwitchToUseAnotherSlot() throws Exception {
        RootState root = RootState.get();
        MLGModule mlg = (MLGModule) root.modules().get("mlg");
        boolean added = false;
        if (mlg == null) {
            mlg = new MLGModule();
            root.modules().register(mlg);
            added = true;
        }
        boolean wasEnabled = mlg.isEnabled();
        boolean wasAuto = mlg.setting("auto_switch").asBool();
        try {
            mlg.setEnabled(true);
            mlg.setting("auto_switch").setBool(false);
            Client client = new Client();
            Stack bucket = new Stack();
            bucket.item = new Item();
            client.thePlayer.inventory.main[5] = bucket;
            client.hitResult = new Hit();
            CbBridge bridge = bridge(client);
            assertTrue(!invoke(bridge, "applyMLG", true));
            mlg.setting("auto_switch").setBool(true);
            client.thePlayer.inventory.currentItem = 3;
            assertTrue(invoke(bridge, "applyMLG", true));
            assertEquals(1, client.rightClicks);
        } finally {
            mlg.setEnabled(wasEnabled);
            mlg.setting("auto_switch").setBool(wasAuto);
            if (added) root.modules().unregister("mlg");
        }
    }

    @Test
    void mlgLegitRandomizesRestoresPitchAndStaticUsesExactPitch() throws Exception {
        RootState root = RootState.get();
        MLGModule mlg = (MLGModule) root.modules().get("mlg");
        boolean added = false;
        if (mlg == null) {
            mlg = new MLGModule();
            root.modules().register(mlg);
            added = true;
        }
        boolean was = mlg.isEnabled();
        String wasMode = mlg.setting("mode").asModeName();
        boolean wasAuto = mlg.setting("auto_switch").asBool();
        boolean wasRestore = mlg.setting("restore_rotation").asBool();
        double wasAim = mlg.setting("aim_pitch").asNumber();
        try {
            mlg.setEnabled(true);
            mlg.setting("auto_switch").setBool(true);
            mlg.setting("restore_rotation").setBool(true);
            mlg.setting("mode").setMode("LEGIT");
            mlg.setting("aim_pitch").setNumber(75.0);
            mlg.setRngForTests(new dev.aac.core.human.Rng(12L));
            Client legit = new Client();
            Stack bucket = new Stack();
            bucket.item = new Item();
            legit.thePlayer.inventory.main[5] = bucket;
            legit.thePlayer.rotationPitch = 10.0f;
            legit.hitResult = new Hit();
            CbBridge bridge = bridge(legit);
            assertTrue(invoke(bridge, "applyMLG", true));
            assertEquals(10.0f, legit.thePlayer.rotationPitch, 1.0e-5f);

            mlg.setting("mode").setMode("STATIC");
            mlg.setting("restore_rotation").setBool(false);
            Client fixed = new Client();
            fixed.thePlayer.inventory.main[5] = bucket;
            fixed.thePlayer.rotationPitch = 10.0f;
            fixed.hitResult = new Hit();
            CbBridge bridge2 = bridge(fixed);
            assertTrue(invoke(bridge2, "applyMLG", true));
            assertEquals(75.0f, fixed.thePlayer.rotationPitch, 1.0e-5f);
        } finally {
            mlg.setEnabled(was);
            mlg.setting("mode").setMode(wasMode);
            mlg.setting("auto_switch").setBool(wasAuto);
            mlg.setting("restore_rotation").setBool(wasRestore);
            mlg.setting("aim_pitch").setNumber(wasAim);
            if (added) root.modules().unregister("mlg");
        }
    }

    @Test
    void mlgSilentAimLeavesClientPitchUntouched() throws Exception {
        RootState root = RootState.get();
        MLGModule mlg = (MLGModule) root.modules().get("mlg");
        boolean added = false;
        if (mlg == null) {
            mlg = new MLGModule();
            root.modules().register(mlg);
            added = true;
        }
        boolean was = mlg.isEnabled();
        boolean wasAuto = mlg.setting("auto_switch").asBool();
        boolean wasSilent = mlg.setting("silent_aim").asBool();
        double wasAim = mlg.setting("aim_pitch").asNumber();
        try {
            mlg.setEnabled(true);
            mlg.setting("auto_switch").setBool(true);
            mlg.setting("silent_aim").setBool(true);
            mlg.setting("aim_pitch").setNumber(90.0);
            mlg.setRngForTests(new dev.aac.core.human.Rng(5L));
            Client client = new Client();
            Stack bucket = new Stack();
            bucket.item = new Item();
            client.thePlayer.inventory.main[5] = bucket;
            client.thePlayer.rotationPitch = 12.0f;
            client.hitResult = new Hit();
            CbBridge bridge = bridge(client);
            assertTrue(invoke(bridge, "applyMLG", true));
            assertEquals(12.0f, client.thePlayer.rotationPitch, 1.0e-5f);
            assertEquals(1, client.rightClicks);
        } finally {
            mlg.setEnabled(was);
            mlg.setting("auto_switch").setBool(wasAuto);
            mlg.setting("silent_aim").setBool(wasSilent);
            mlg.setting("aim_pitch").setNumber(wasAim);
            if (added) root.modules().unregister("mlg");
        }
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", field(Client.class, "thePlayer"));
        set(bridge, "fWorld", field(Client.class, "theWorld"));
        set(bridge, "fScreen", field(Client.class, "currentScreen"));
        set(bridge, "fOnGround", field(Player.class, "onGround"));
        set(bridge, "fFallDistance", field(Player.class, "fallDistance"));
        set(bridge, "fMotionY", field(Player.class, "motionY"));
        set(bridge, "fPosX", field(Player.class, "posX"));
        set(bridge, "fPosY", field(Player.class, "posY"));
        set(bridge, "fPosZ", field(Player.class, "posZ"));
        set(bridge, "fPitch", field(Player.class, "rotationPitch"));
        set(bridge, "fHitResult", field(Client.class, "hitResult"));
        set(bridge, "fHitKind", field(Hit.class, "type"));
        set(bridge, "fBlockHit", field(HitType.class, "BLOCK"));
        set(bridge, "mHitPos", method(Hit.class, "IlIIIllllIIlIlIllIllllIII"));
        set(bridge, "fInventory", field(Player.class, "inventory"));
        set(bridge, "fCurrentItem", field(Inventory.class, "currentItem"));
        set(bridge, "fMainInventory", field(Inventory.class, "main"));
        set(bridge, "fStackSize", field(Stack.class, "size"));
        set(bridge, "fItem", field(Stack.class, "item"));
        Method getId = Item.class.getDeclaredMethod("getId", Item.class);
        getId.setAccessible(true);
        set(bridge, "mItemId", getId);
        set(bridge, "mRightClickMouse", method(Client.class, "rightClickMouse"));
        set(bridge, "fRightClickDelayTimer", field(Client.class, "rightClickDelayTimer"));
        set(bridge, "lastRightClickTick", -1L);
        return bridge;
    }

    private static boolean invoke(Object target, String name, boolean arg) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, boolean.class);
        m.setAccessible(true);
        return Boolean.TRUE.equals(m.invoke(target, Boolean.valueOf(arg)));
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Method method(Class<?> type, String name) throws Exception {
        Method m = type.getDeclaredMethod(name);
        m.setAccessible(true);
        return m;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
