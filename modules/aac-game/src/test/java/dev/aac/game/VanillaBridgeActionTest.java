package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.AutoGapModule;
import dev.aac.core.modules.HitSelectModule;
import dev.aac.core.modules.MLGModule;
import dev.aac.core.modules.NoClickDelayModule;
import dev.aac.core.modules.StrafeModule;
import dev.aac.core.state.AacModule;
import dev.aac.mapping.MappingTable;
import dev.aac.mapping.Mappings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class VanillaBridgeActionTest extends BridgeTestFixture {
    private final MappingTable names = new MappingTable();
    private final Client client = new Client();
    private final Player player = client.thePlayer;
    private final Keys keys = client.gameSettings;
    private long now;
    private final VanillaBridge bridge = new VanillaBridge(() -> now);

    // Stand-ins keep readable names but expose only members present in the bundled 1.8.9 table.
    private void map(String path, Class<?> type) {
        String owner = "net/minecraft/" + path;
        MappingTable vanilla = Mappings.forObf("1.8.9");
        names.addClass(owner, type.getName());
        for (String name : vanilla.fieldsView().getOrDefault(owner, Collections.emptyMap()).keySet()) {
            names.addField(owner, name, name);
        }
        for (String signature : vanilla.methodsView().getOrDefault(owner, Collections.emptyMap()).keySet()) {
            int n = signature.indexOf('(');
            String name = signature.substring(0, n);
            names.addMethod(owner, name, signature.substring(n), name);
        }
    }

    @BeforeEach
    void bindClient() throws Exception {
        map("client/Minecraft", Client.class);
        map("client/settings/GameSettings", Keys.class);
        map("client/settings/KeyBinding", Key.class);
        map("entity/Entity", Player.class);
        map("entity/EntityLivingBase", Player.class);
        map("entity/player/EntityPlayer", Player.class);
        map("entity/player/PlayerCapabilities", Player.class);
        map("entity/player/InventoryPlayer", Inventory.class);
        map("world/World", World.class);
        map("world/WorldProvider", World.class);
        map("util/MovingObjectPosition", Hit.class);
        map("util/BlockPos", Pos.class);
        map("util/EnumFacing", Face.class);
        map("item/ItemStack", Stack.class);
        map("item/Item", Item.class);
        map("init/Items", Item.class);
        field(VanillaBridge.class, "minecraft").set(bridge, client);
        field(VanillaBridge.class, "mcClass").set(bridge, Client.class);
        field(VanillaBridge.class, "loader").set(bridge, getClass().getClassLoader());
        field(VanillaBridge.class, "names").set(bridge, new NameResolver(NameResolver.Mode.OBF, names));
        VanillaBridge.findMethod(VanillaBridge.class, "bindMinecraft", new Class<?>[0]).invoke(bridge);
    }

    private <T extends AacModule> T enable(T module) {
        RootState.get().modules().register(module);
        module.setEnabled(true);
        return module;
    }

    @Test
    void leftClickUsesOneClockSampleAndLeavesRightClickIndependent() {
        NoClickDelayModule delay = enable(new NoClickDelayModule());
        delay.setting("max_clicks").setNumber(8);
        bridge.leftClick();
        assertEquals(1, client.clicks);
        client.leftClickCounter = 10;
        now = 399_999_999L;
        bridge.leftClick();
        assertEquals(1, client.clicks);
        assertEquals(10, client.leftClickCounter);
        bridge.rightClick();
        assertEquals(1, client.uses);
        now++;
        bridge.leftClick();
        assertEquals(2, client.clicks);
        delay.setting("enabled_delay").setBool(false);
        bridge.leftClick();
        delay.setEnabled(false);
        bridge.leftClick();
        assertEquals(4, client.clicks);
    }

    @Test
    void rejectedAndFailedClicksDoNotConsumeCooldown() {
        NoClickDelayModule delay = enable(new NoClickDelayModule());
        HitSelectModule gate = enable(new HitSelectModule());
        gate.setting("mode").setMode("NEVER");
        bridge.leftClick();
        gate.setEnabled(false);
        client.theWorld = null;
        bridge.leftClick();
        client.theWorld = new World();
        client.currentScreen = new Object();
        bridge.leftClick();
        client.currentScreen = null;
        client.failClick = true;
        bridge.leftClick();
        assertEquals(0, client.clicks);
        assertTrue(delay.canClick(now));
        client.failClick = false;
        bridge.leftClick();
        assertEquals(1, client.clicks);
        assertFalse(delay.canClick(now));
    }

    @Test
    void strafeOnlyAddsTheAdaptiveAirInputDelta() {
        enable(new StrafeModule());
        keys.keyBindForward.pressed = keys.keyBindLeft.pressed = true;
        player.motionX = 0.4;
        player.motionZ = -0.1;
        bridge.tick(client);
        double delta = player.jumpMovementFactor * 0.25 / Math.sqrt(2);
        assertEquals(0.4 + delta, player.motionX, 1e-10);
        assertEquals(-0.1, player.motionZ);
        player.rotationYaw = 90;
        bridge.tick(client);
        assertEquals(0.4 + delta, player.motionX, 1e-10);
        assertEquals(-0.1 + delta, player.motionZ, 1e-10);
        assertEquals(-0.6, player.motionY);
    }

    @Test
    void strafeRespectsReversedAxesOppositeKeysAndMode() {
        StrafeModule strafe = enable(new StrafeModule());
        strafe.setting("mode").setMode("NORMAL");
        strafe.setting("factor").setNumber(1.5);
        keys.keyBindForward.pressed = keys.keyBindBack.pressed = keys.keyBindRight.pressed = true;
        bridge.tick(client);
        assertEquals(-0.01, player.motionX, 1e-8);
        assertEquals(0, player.motionZ);
        keys.keyBindLeft.pressed = true;
        keys.keyBindForward.pressed = false;
        bridge.tick(client);
        assertEquals(-0.01, player.motionX, 1e-8);
        assertEquals(-0.01, player.motionZ, 1e-8);
    }

    @Test
    void airActionsSkipGroundGuiFlightLiquidMissingWorldAndDisabledModules() {
        StrafeModule strafe = enable(new StrafeModule());
        MLGModule mlg = enable(new MLGModule());
        keys.keyBindLeft.pressed = keys.keyBindForward.pressed = true;
        player.onGround = true;
        bridge.tick(client);
        player.onGround = false;
        client.currentScreen = new Object();
        bridge.tick(client);
        client.currentScreen = null;
        player.isFlying = true;
        bridge.tick(client);
        player.isFlying = false;
        player.wet = true;
        bridge.tick(client);
        player.wet = false;
        client.theWorld = null;
        bridge.tick(client);
        client.theWorld = new World();
        strafe.setEnabled(false);
        mlg.setEnabled(false);
        bridge.tick(client);
        assertEquals(0, player.motionX);
        assertEquals(0, player.motionZ);
        assertEquals(0, client.uses);
    }

    @Test
    void overlayFocusLossBlocksActionsEvenWithoutAVanillaScreen() {
        enable(new StrafeModule());
        enable(new MLGModule());
        enable(new NoClickDelayModule());
        keys.keyBindLeft.pressed = keys.keyBindForward.pressed = true;
        client.inGameHasFocus = false;
        bridge.tick(client);
        bridge.leftClick();
        assertEquals(0, player.motionX);
        assertEquals(0, client.uses);
        assertEquals(0, client.clicks);
    }

    @Test
    void mlgUsesWaterFromHotbarAndRestoresSelectionWithCooldown() {
        MLGModule mlg = enable(new MLGModule());
        mlg.setting("auto_switch").setBool(true);
        mlg.setting("delay").setNumber(2);
        bridge.tick(client);
        assertEquals(1, client.uses);
        assertEquals(8, client.usedSlot);
        assertEquals(2, bridge.selectedSlot());
        bridge.tick(client);
        assertEquals(1, client.uses);
        bridge.tick(client);
        assertEquals(2, client.uses);
    }

    @Test
    void mlgRequiresAutoSwitchWhenBucketIsInAnotherSlot() {
        MLGModule mlg = enable(new MLGModule());
        bridge.tick(client);
        assertEquals(0, client.uses);
        mlg.setting("auto_switch").setBool(true);
        bridge.tick(client);
        assertEquals(1, client.uses);
    }

    @Test
    void bucketUseTakesPriorityOverConsumablesOnlyForThatTick() {
        enable(new MLGModule()).setting("auto_switch").setBool(true);
        enable(new AutoGapModule());
        player.inventory.mainInventory[1] = new Stack(new Item("item.appleGold"));
        bridge.tick(client);
        assertEquals(1, client.uses);
        assertEquals(8, client.usedSlot);
        player.onGround = true;
        bridge.tick(client);
        assertEquals(2, client.uses);
        assertEquals(1, client.usedSlot);
    }

    @Test
    void failedBucketClickRestoresSelectionAndAllowsLaterUse() {
        enable(new MLGModule()).setting("auto_switch").setBool(true);
        client.failUse = true;
        bridge.tick(client);
        assertEquals(8, client.usedSlot);
        assertEquals(0, client.uses);
        assertEquals(2, bridge.selectedSlot());
        client.failUse = false;
        bridge.tick(client);
        assertEquals(1, client.uses);
        assertEquals(2, bridge.selectedSlot());
    }

    @Test
    void mlgRequiresARealBucketAndEligibleDescent() {
        MLGModule mlg = enable(new MLGModule());
        Stack[] slots = player.inventory.mainInventory;
        slots[9] = slots[8];
        slots[8] = new Stack(new Item());
        bridge.tick(client);
        slots[8] = slots[9];
        slots[8].stackSize = 0;
        bridge.tick(client);
        slots[8].stackSize = 1;
        player.motionY = 0.2;
        bridge.tick(client);
        player.motionY = -0.3;
        player.fallDistance = 1;
        bridge.tick(client);
        player.fallDistance = 3;
        keys.keyBindUseItem.pressed = true;
        bridge.tick(client);
        keys.keyBindUseItem.pressed = false;
        mlg.setting("chance").setNumber(0);
        bridge.tick(client);
        assertEquals(0, client.uses);
        assertEquals(2, bridge.selectedSlot());
    }

    @Test
    void mlgRejectsUnsafeOrStaleHitsBeforeConsumingCooldown() {
        enable(new MLGModule()).setting("auto_switch").setBool(true);
        ((MLGModule) RootState.get().modules().get("mlg")).setting("delay").setNumber(5);
        Hit hit = client.objectMouseOver;
        hit.typeOfHit = Type.MISS;
        bridge.tick(client);
        hit.typeOfHit = Type.BLOCK;
        hit.sideHit = Face.NORTH;
        bridge.tick(client);
        hit.sideHit = Face.UP;
        client.theWorld.vaporizes = true;
        bridge.tick(client);
        client.theWorld.vaporizes = false;
        player.posX = 1;
        bridge.tick(client);
        player.posX = -0.1;
        client.theWorld.trace = new Hit();
        bridge.tick(client);
        assertEquals(0, client.uses);
        client.theWorld.trace = hit;
        bridge.tick(client);
        assertEquals(1, client.uses);
    }

    @Test
    void missingBindingsLeaveMotionAndSelectionUntouched() {
        names.addField("net/minecraft/init/Items", "water_bucket", "missing");
        names.addField("net/minecraft/client/settings/GameSettings", "keyBindRight", "missing");
        enable(new StrafeModule());
        enable(new MLGModule());
        keys.keyBindForward.pressed = keys.keyBindLeft.pressed = true;
        bridge.tick(client);
        bridge.tick(client);
        assertEquals(0, player.motionX);
        assertEquals(0, client.uses);
        assertEquals(2, bridge.selectedSlot());
    }

    private static class Client {
        final Player thePlayer = new Player();
        final Keys gameSettings = new Keys();
        final Hit objectMouseOver = new Hit();
        World theWorld = new World();
        Object currentScreen;
        int clicks, uses, usedSlot, leftClickCounter;
        boolean failClick, failUse;
        boolean inGameHasFocus = true;

        Client() { theWorld.trace = objectMouseOver; }
        void clickMouse() {
            if (failClick) throw new IllegalStateException();
            clicks++;
        }
        void rightClickMouse() {
            usedSlot = thePlayer.inventory.currentItem;
            if (failUse) throw new IllegalStateException();
            uses++;
        }
    }

    private static class Key {
        boolean pressed;
    }

    private static class Keys {
        final Key keyBindAttack = new Key(), keyBindUseItem = new Key(), keyBindSneak = new Key();
        final Key keyBindForward = new Key(), keyBindBack = new Key(), keyBindLeft = new Key(), keyBindRight = new Key();
    }

    private static class Player {
        final Player capabilities = this;
        final Inventory inventory = new Inventory();
        double posX = -0.1, posY = 66, posZ, motionX, motionY = -0.6, motionZ;
        float fallDistance = 3, rotationYaw, jumpMovementFactor = 0.02f;
        boolean onGround, isFlying, wet;

        boolean isEntityAlive() { return true; }
        float getHealth() { return 5f; }
        boolean isUsingItem() { return false; }
        boolean isSpectator() { return false; }
        boolean isRiding() { return false; }
        boolean isInWater() { return wet; }
        boolean isInLava() { return false; }
        boolean isOnLadder() { return false; }
    }

    private static class Inventory {
        int currentItem = 2;
        final Stack[] mainInventory = new Stack[36];
        Inventory() { mainInventory[8] = new Stack(Item.water_bucket); }
    }

    private static class Stack {
        final Item item;
        int stackSize = 1;
        Stack(Item item) { this.item = item; }
    }

    private static class Item {
        static final Item water_bucket = new Item();
        final String name;
        Item() { this("item.bucket"); }
        Item(String name) { this.name = name; }
        String getUnlocalizedName() { return name; }
        Hit getMovingObjectPositionFromPlayer(World world, Player player, boolean liquids) {
            return liquids ? null : world.trace;
        }
    }

    private static class World {
        final World provider = this;
        Hit trace;
        boolean vaporizes;
        boolean doesWaterVaporize() { return vaporizes; }
        boolean isBlockLoaded(Pos pos) { return true; }
        boolean isAirBlock(Pos pos) { return pos.y > 63; }
    }

    private enum Face { UP, NORTH }
    private enum Type { BLOCK, MISS }

    private static class Hit {
        Type typeOfHit = Type.BLOCK;
        Face sideHit = Face.UP;
        final Pos pos = new Pos(63);
        Pos getBlockPos() { return pos; }
    }

    private static class Pos {
        final int x = -1, y, z = 0;
        Pos(int y) { this.y = y; }
        Pos offset(Face face) { return new Pos(y + 1); }
    }
}
