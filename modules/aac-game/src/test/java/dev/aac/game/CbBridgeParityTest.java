package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.AimAssistModule;
import dev.aac.core.modules.AutoGapModule;
import dev.aac.core.modules.AutoReconnectModule;
import dev.aac.core.modules.AutoRespawnModule;
import dev.aac.core.modules.AutoHealModule;
import dev.aac.core.modules.HitSelectModule;
import dev.aac.core.modules.InventoryCleanerModule;
import dev.aac.core.modules.NoFallModule;
import dev.aac.core.modules.NoHitDelayModule;
import dev.aac.core.modules.TimeChangerModule;
import dev.aac.core.modules.VelocityModule;
import dev.aac.core.modules.WeatherChangerModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeParityTest extends BridgeTestFixture {

    @BeforeEach
    void setUpTicks() throws Exception {
        field(RootState.class, "ticks").setLong(RootState.get(), 100L);
    }

    static final class FakeItem {
        final int id;
        FakeItem(int id) { this.id = id; }
        static int id(FakeItem item) { return item.id; }
    }

    static final class FakeStack {
        FakeItem item;
        int size;
        int damage;
        Object tag;
        int maxStackSize = 64;
        boolean damageable;
        String name;

        FakeStack(FakeItem item, int size, String name) {
            this.item = item;
            this.size = size;
            this.name = name;
        }
        int maxStackSize() { return maxStackSize; }
        boolean damageable() { return damageable; }
        String displayName() { return name; }
    }

    static final class FakeInventory {
        FakeStack[] stacks = new FakeStack[36];
        int currentItem;
    }

    static final class FakeKB {
        boolean pressed;
    }

    static final class FakeGS {
        FakeKB use = new FakeKB();
    }

    static final class FakePlayer {
        FakeInventory inventory;
        float health = 5f;
        boolean using;
        int swings;
        float health() { return health; }
        boolean usingItem() { return using; }
        void swingItem() { swings++; }
    }

    static final class FakeMc {
        FakePlayer player;
        Object world = new Object();
        FakeGS settings = new FakeGS();
        int rightClicks;
        int leftClicks;

        void rightClickMouse() { rightClicks++; }
        void clickMouse() { leftClicks++; }
    }

    private static Method method(Class<?> type, String name, Class<?>... params) throws Exception {
        Method m = type.getDeclaredMethod(name, params);
        m.setAccessible(true);
        return m;
    }

    private static void set(Object target, Class<?> owner, String name, Object value) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static Object get(Object target, Class<?> owner, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static void setBridge(CbBridge bridge, String name, Object value) throws Exception {
        set(bridge, CbBridge.class, name, value);
    }

    private static CbBridge hotbarBridge(FakeMc mc) throws Exception {
        mc.player = new FakePlayer();
        mc.player.inventory = new FakeInventory();
        CbBridge bridge = new CbBridge();
        setBridge(bridge, "minecraft", mc);
        setBridge(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        setBridge(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        setBridge(bridge, "fSettings", FakeMc.class.getDeclaredField("settings"));
        setBridge(bridge, "fInventory", FakePlayer.class.getDeclaredField("inventory"));
        setBridge(bridge, "fMainInventory", FakeInventory.class.getDeclaredField("stacks"));
        setBridge(bridge, "fCurrentItem", FakeInventory.class.getDeclaredField("currentItem"));
        setBridge(bridge, "fStackSize", FakeStack.class.getDeclaredField("size"));
        setBridge(bridge, "fItem", FakeStack.class.getDeclaredField("item"));
        setBridge(bridge, "fDamage", FakeStack.class.getDeclaredField("damage"));
        setBridge(bridge, "fTag", FakeStack.class.getDeclaredField("tag"));
        setBridge(bridge, "fUseKey", FakeGS.class.getDeclaredField("use"));
        setBridge(bridge, "fPressed", FakeKB.class.getDeclaredField("pressed"));
        setBridge(bridge, "mItemId", method(FakeItem.class, "id", FakeItem.class));
        setBridge(bridge, "mDisplayName", method(FakeStack.class, "displayName"));
        setBridge(bridge, "mMaxStackSize", method(FakeStack.class, "maxStackSize"));
        setBridge(bridge, "mDamageable", method(FakeStack.class, "damageable"));
        setBridge(bridge, "mUsingItem", method(FakePlayer.class, "usingItem"));
        setBridge(bridge, "mHealthGetter", method(FakePlayer.class, "health"));
        setBridge(bridge, "mRightClickMouse", method(FakeMc.class, "rightClickMouse"));
        return bridge;
    }

    private static void invoke(CbBridge bridge, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = CbBridge.class.getDeclaredMethod(name, types);
        m.setAccessible(true);
        m.invoke(bridge, args);
    }

    @Test
    void leftClickHonorsHitSelectNoHitDelayAndFakeSwing() throws Exception {
        FakeMc mc = new FakeMc();
        CbBridge bridge = hotbarBridge(mc);
        setBridge(bridge, "mClickMouse", method(FakeMc.class, "clickMouse"));
        setBridge(bridge, "mSwing", method(FakePlayer.class, "swingItem"));
        NoHitDelayModule noHit = new NoHitDelayModule();
        RootState.get().modules().register(noHit);
        noHit.setEnabled(true);
        noHit.setting("delay_ticks").setNumber(4.0);
        bridge.leftClick();
        bridge.leftClick();
        assertEquals(1, mc.leftClicks);
        RootState.get().modules().unregister("no_hit_delay");

        HitSelectModule select = new HitSelectModule();
        RootState.get().modules().register(select);
        select.setEnabled(true);
        select.setting("mode").setMode("NEVER");
        bridge.leftClick();
        assertEquals(1, mc.leftClicks);
        select.setting("fake_swing").setBool(true);
        bridge.leftClick();
        assertEquals(1, mc.player.swings);
    }

    @Test
    void staticFilterAndFoodHelpersCoverNewSettings() {
        assertTrue(CbBridge.matchesFilter("Enchanted Golden Apple", "golden_apple, enchanted"));
        assertFalse(CbBridge.matchesFilter("Golden Apple", "enchanted"));
        assertTrue(CbBridge.matchesFilter("Diamond Pickaxe", "pickaxe, axe"));
        assertFalse(CbBridge.matchesFilter("Diamond Pickaxe", "shovel"));
        assertEquals("healing instant_health", CbBridge.potionEffectName(6));
        assertEquals("regeneration", CbBridge.potionEffectName(10));
        assertTrue(CbBridge.foodSaturation(364) > CbBridge.foodSaturation(260));
        assertTrue(CbBridge.isWeaponId(276));
        assertFalse(CbBridge.isWeaponId(260));
    }

    @Test
    void wireModulesInstallsAimAssistProvider() throws Exception {
        AimAssistModule aim = new AimAssistModule();
        RootState.get().modules().register(aim);
        CbBridge bridge = new CbBridge();
        invoke(bridge, "wireModules", new Class<?>[0]);
        assertNotNull(get(aim, AimAssistModule.class, "provider"));
    }

    static final class TimeWorld {
        long time = 42L;
        long getTime() { return time; }
        void setTime(long value) { time = value; }
    }

    static final class TimeGS {
        FakeKB back = new FakeKB();
    }

    static final class TimeMc {
        TimeWorld world = new TimeWorld();
        TimeGS settings = new TimeGS();
    }

    @Test
    void backKeyAndWorldTimeUseBoundMembers() throws Exception {
        TimeMc mc = new TimeMc();
        CbBridge bridge = new CbBridge();
        setBridge(bridge, "minecraft", mc);
        setBridge(bridge, "fWorld", TimeMc.class.getDeclaredField("world"));
        setBridge(bridge, "fSettings", TimeMc.class.getDeclaredField("settings"));
        setBridge(bridge, "fBackKey", TimeGS.class.getDeclaredField("back"));
        setBridge(bridge, "fPressed", FakeKB.class.getDeclaredField("pressed"));
        setBridge(bridge, "mGetWorldTime", method(TimeWorld.class, "getTime"));
        setBridge(bridge, "mSetWorldTime", method(TimeWorld.class, "setTime", long.class));
        assertEquals(42L, bridge.worldTime());
        bridge.setWorldTime(18000L);
        assertEquals(18000L, mc.world.time);
        assertFalse(bridge.backKeyDown());
        mc.settings.back.pressed = true;
        assertTrue(bridge.backKeyDown());
    }

    @Test
    void hotbarAppliesGappleFilterAndHealFallback() throws Exception {
        FakeMc mc = new FakeMc();
        CbBridge bridge = hotbarBridge(mc);
        mc.player.inventory.stacks[1] = new FakeStack(new FakeItem(322), 5, "Golden Apple");
        mc.player.inventory.stacks[3] = new FakeStack(new FakeItem(322), 5, "Enchanted Golden Apple");
        AutoGapModule gap = new AutoGapModule();
        RootState.get().modules().register(gap);
        gap.setEnabled(true);
        gap.setting("gapple_filter").setText("enchanted");
        invoke(bridge, "applyHotbar", new Class<?>[]{boolean.class}, true);
        assertEquals(1, mc.rightClicks);
        assertEquals(3, mc.player.inventory.currentItem);

        // AutoHeal falls back to the other healing item when the primary slot is missing.
        RootState.get().modules().unregister("auto_gap");
        field(RootState.class, "ticks").setLong(RootState.get(), 110L);
        resetInventory(mc);
        mc.player.inventory.stacks[2] = new FakeStack(new FakeItem(322), 5, "Golden Apple");
        AutoHealModule heal = new AutoHealModule();
        RootState.get().modules().register(heal);
        heal.setEnabled(true);
        heal.setting("allow_fallback").setBool(true);
        heal.setting("mode").setMode("POTION");
        invoke(bridge, "applyHotbar", new Class<?>[]{boolean.class}, true);
        assertEquals(1, mc.rightClicks);
        assertEquals(2, mc.player.inventory.currentItem);
    }

    private static void resetInventory(FakeMc mc) {
        for (int i = 0; i < mc.player.inventory.stacks.length; i++) mc.player.inventory.stacks[i] = null;
        mc.player.inventory.currentItem = 0;
        mc.rightClicks = 0;
    }

    static final class MotionPlayer {
        boolean onGround = false;
        double fallDistance = 5.0;
        double motionX = 10.0;
        double motionY = 30.0;
        double motionZ = 20.0;
        int hurtTime = 5;
    }

    static final class MotionWorld {
        long time = -1L;
        float rain = -1f;
        float thunder = -1f;
        void setTime(long value) { time = value; }
        void setRain(float value) { rain = value; }
        void setThunder(float value) { thunder = value; }
    }

    static final class MotionMc {
        MotionPlayer player = new MotionPlayer();
        MotionWorld world = new MotionWorld();
    }

    @Test
    void noFallVelocityAndWorldTweaksUseMappedFields() throws Exception {
        MotionMc mc = new MotionMc();
        CbBridge bridge = new CbBridge();
        setBridge(bridge, "minecraft", mc);
        setBridge(bridge, "fPlayer", MotionMc.class.getDeclaredField("player"));
        setBridge(bridge, "fWorld", MotionMc.class.getDeclaredField("world"));
        setBridge(bridge, "fOnGround", MotionPlayer.class.getDeclaredField("onGround"));
        setBridge(bridge, "fFallDistance", MotionPlayer.class.getDeclaredField("fallDistance"));
        setBridge(bridge, "fMotionX", MotionPlayer.class.getDeclaredField("motionX"));
        setBridge(bridge, "fMotionY", MotionPlayer.class.getDeclaredField("motionY"));
        setBridge(bridge, "fMotionZ", MotionPlayer.class.getDeclaredField("motionZ"));
        setBridge(bridge, "fHurtTime", MotionPlayer.class.getDeclaredField("hurtTime"));
        setBridge(bridge, "mSetWorldTime", method(MotionWorld.class, "setTime", long.class));
        setBridge(bridge, "mSetRainStrength", method(MotionWorld.class, "setRain", float.class));
        setBridge(bridge, "mSetThunderStrength", method(MotionWorld.class, "setThunder", float.class));

        NoFallModule noFall = new NoFallModule();
        RootState.get().modules().register(noFall);
        noFall.setEnabled(true);
        invoke(bridge, "applyNoFall", new Class<?>[]{boolean.class}, true);
        assertEquals(0.0, mc.player.fallDistance, 1e-9);

        VelocityModule velocity = new VelocityModule();
        RootState.get().modules().register(velocity);
        velocity.setEnabled(true);
        velocity.setting("mode").setMode("STATIC");
        velocity.setting("horizontal").setNumber(50.0);
        velocity.setting("vertical").setNumber(50.0);
        invoke(bridge, "applyVelocity", new Class<?>[0]);
        assertEquals(5.0, mc.player.motionX, 1e-9);
        assertEquals(10.0, mc.player.motionZ, 1e-9);
        assertEquals(15.0, mc.player.motionY, 1e-9);

        TimeChangerModule time = new TimeChangerModule();
        RootState.get().modules().register(time);
        time.setEnabled(true);
        WeatherChangerModule weather = new WeatherChangerModule();
        RootState.get().modules().register(weather);
        weather.setEnabled(true);
        weather.setting("mode").setMode("RAIN");
        weather.setting("rain_intensity").setNumber(5.0);
        invoke(bridge, "applyWorldTweaks", new Class<?>[0]);
        assertEquals(1000L, mc.world.time);
        assertEquals(0.6f, mc.world.rain, 1e-6f);
        assertEquals(0.0f, mc.world.thunder, 1e-6f);
    }

    static final class FakeButton {
        String displayString;
        boolean visible = true;
        boolean enabled = true;

        FakeButton(String displayString) { this.displayString = displayString; }
    }

    static final class FakeScreen {
        List<FakeButton> buttonList = new ArrayList<FakeButton>();
        String reason = "";
        int clicks;

        void actionPerformed(FakeButton button) { clicks++; }
    }

    static final class ScreenMc {
        Object world = new Object();
        Object player = new Object();
        FakeScreen screen;
    }

    @Test
    void screenActionsClickRespawnAndReconnectButtonsOnce() throws Exception {
        ScreenMc mc = new ScreenMc();
        FakeScreen death = new FakeScreen();
        death.buttonList.add(new FakeButton("Respawn"));
        mc.screen = death;
        CbBridge bridge = new CbBridge();
        setBridge(bridge, "minecraft", mc);
        setBridge(bridge, "fPlayer", ScreenMc.class.getDeclaredField("player"));
        setBridge(bridge, "fWorld", ScreenMc.class.getDeclaredField("world"));
        setBridge(bridge, "fScreen", ScreenMc.class.getDeclaredField("screen"));
        AutoRespawnModule respawn = new AutoRespawnModule();
        RootState.get().modules().register(respawn);
        respawn.setEnabled(true);
        respawn.setting("delay").setNumber(0.0);
        invoke(bridge, "applyScreenActions", new Class<?>[0]);
        invoke(bridge, "applyScreenActions", new Class<?>[0]);
        assertEquals(1, death.clicks);

        RootState.get().modules().unregister("auto_respawn");
        ScreenMc gone = new ScreenMc();
        gone.world = null;
        gone.player = null;
        FakeScreen disconnect = new FakeScreen();
        disconnect.reason = "You are kicked from the server";
        disconnect.buttonList.add(new FakeButton("Reconnect"));
        gone.screen = disconnect;
        CbBridge bridge2 = new CbBridge();
        setBridge(bridge2, "minecraft", gone);
        setBridge(bridge2, "fPlayer", ScreenMc.class.getDeclaredField("player"));
        setBridge(bridge2, "fWorld", ScreenMc.class.getDeclaredField("world"));
        setBridge(bridge2, "fScreen", ScreenMc.class.getDeclaredField("screen"));
        AutoReconnectModule reconnect = new AutoReconnectModule();
        RootState.get().modules().register(reconnect);
        reconnect.setEnabled(true);
        invoke(bridge2, "applyScreenActions", new Class<?>[0]);
        invoke(bridge2, "applyScreenActions", new Class<?>[0]);
        assertEquals(1, disconnect.clicks);
    }

    static final class InvStack {
        FakeItem item;
        int size;
        int damage;
        Object tag;
        int maxStackSize = 64;
        boolean damageable;
        String name;

        InvStack(FakeItem item, int size, String name) {
            this.item = item;
            this.size = size;
            this.name = name;
        }
        int maxStackSize() { return maxStackSize; }
        boolean damageable() { return damageable; }
        String displayName() { return name; }
    }

    static final class InvInventory {
        InvStack[] stacks = new InvStack[36];
        InvStack[] armor = new InvStack[4];
        int currentItem;
        InvStack cursor;
    }

    static final class InvContainer {
        int windowId = 7;
    }

    static final class InvPlayer {
        InvInventory inventory;
        InvContainer openContainer;
        InvContainer playerContainer;
    }

    static final class InvScreen {
        InvContainer container;
    }

    static final class InvWorld {
    }

    static final class InvController {
        final List<int[]> clicks = new ArrayList<int[]>();

        InvStack windowClick(int windowId, int slot, int button, int mode, InvPlayer player) {
            clicks.add(new int[]{windowId, slot, button, mode});
            InvInventory inv = player.inventory;
            InvStack[] stacks = inv.stacks;
            int index = slot >= 36 && slot <= 44 ? slot - 36 : slot;
            if (mode == 4 && button == 1 && index >= 0 && index < stacks.length) {
                stacks[index] = null;
            }
            return null;
        }
    }

    static final class InvMc {
        InvPlayer player;
        InvWorld world;
        InvScreen screen;
        InvController controller;
    }

    @Test
    void inventoryCleanerDropsExtraStacksOnCbPlayerContainer() throws Exception {
        InvMc mc = new InvMc();
        mc.player = new InvPlayer();
        mc.player.inventory = new InvInventory();
        mc.player.openContainer = new InvContainer();
        mc.player.playerContainer = mc.player.openContainer;
        mc.screen = new InvScreen();
        mc.screen.container = mc.player.openContainer;
        mc.world = new InvWorld();
        mc.controller = new InvController();
        mc.player.inventory.stacks[9] = new InvStack(new FakeItem(1), 1, "Stone");
        mc.player.inventory.stacks[10] = new InvStack(new FakeItem(1), 1, "Stone");
        CbBridge bridge = new CbBridge();
        setBridge(bridge, "minecraft", mc);
        setBridge(bridge, "fPlayer", InvMc.class.getDeclaredField("player"));
        setBridge(bridge, "fWorld", InvMc.class.getDeclaredField("world"));
        setBridge(bridge, "fScreen", InvMc.class.getDeclaredField("screen"));
        setBridge(bridge, "fInventory", InvPlayer.class.getDeclaredField("inventory"));
        setBridge(bridge, "fMainInventory", InvInventory.class.getDeclaredField("stacks"));
        setBridge(bridge, "fArmor", InvInventory.class.getDeclaredField("armor"));
        setBridge(bridge, "fCurrentItem", InvInventory.class.getDeclaredField("currentItem"));
        setBridge(bridge, "fCursor", InvInventory.class.getDeclaredField("cursor"));
        setBridge(bridge, "fStackSize", InvStack.class.getDeclaredField("size"));
        setBridge(bridge, "fItem", InvStack.class.getDeclaredField("item"));
        setBridge(bridge, "fDamage", InvStack.class.getDeclaredField("damage"));
        setBridge(bridge, "fTag", InvStack.class.getDeclaredField("tag"));
        setBridge(bridge, "fOpenContainer", InvPlayer.class.getDeclaredField("openContainer"));
        setBridge(bridge, "fPlayerContainer", InvPlayer.class.getDeclaredField("playerContainer"));
        setBridge(bridge, "fWindowId", InvContainer.class.getDeclaredField("windowId"));
        setBridge(bridge, "fController", InvMc.class.getDeclaredField("controller"));
        setBridge(bridge, "mItemId", method(FakeItem.class, "id", FakeItem.class));
        setBridge(bridge, "mDisplayName", method(InvStack.class, "displayName"));
        setBridge(bridge, "mMaxStackSize", method(InvStack.class, "maxStackSize"));
        setBridge(bridge, "mDamageable", method(InvStack.class, "damageable"));
        setBridge(bridge, "mWindowClick", method(InvController.class, "windowClick",
                int.class, int.class, int.class, int.class, InvPlayer.class));
        InventoryCleanerModule cleaner = new InventoryCleanerModule();
        RootState.get().modules().register(cleaner);
        cleaner.setEnabled(true);
        cleaner.setting("keep").setNumber(1);
        cleaner.setting("delay").setNumber(0);
        invoke(bridge, "applyInventoryManagement", new Class<?>[0]);
        assertEquals(1, mc.controller.clicks.size());
        assertArrayEquals(new int[]{7, 10, 1, 4}, mc.controller.clicks.get(0));
    }

    private static void assertArrayEquals(int[] expected, int[] actual) {
        org.junit.jupiter.api.Assertions.assertArrayEquals(expected, actual);
    }
}
