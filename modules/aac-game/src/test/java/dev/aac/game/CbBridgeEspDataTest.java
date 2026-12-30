package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.ScoreboardModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeEspDataTest extends BridgeTestFixture {
    private static final CbNames[] BUILDS = {CbNames.V_2026_11_0, CbNames.V_2026_12_3};

    @Test
    void itemTargetsReadsEntityItemStackNameRegistryIdAndPositions() throws Exception {
        for (CbNames names : BUILDS) {
            FakeMc mc = new FakeMc();
            FakeEntity self = new FakeEntity(0, 0, 0);
            FakeWorld world = new FakeWorld();
            FakeItem diamond = new FakeItem("minecraft:diamond_sword");
            FakeEntityItem item = new FakeEntityItem(2, 3, -4,
                    new FakeStack(diamond, "Diamond Sword"));
            FakeEntityItem empty = new FakeEntityItem(5, 6, 7, null);
            world.setEntities(Arrays.<Object>asList(self, new FakeEntity(1, 1, 1), item, empty));
            mc.player = self;
            mc.world = world;

            CbBridge bridge = bridge(mc, names);
            Field stackItem = accessible(FakeStack.class.getDeclaredField("item"));
            Method getItem = accessible(FakeStack.class.getDeclaredMethod(names.methodGetItem));
            Field registryField = accessible(FakeItem.class.getDeclaredField("itemRegistry"));
            Method registryName = accessible(FakeRegistry.class.getDeclaredMethod(
                    names.methodRegistryName, Object.class));
            set(bridge, "entityItemType", FakeEntityItem.class);
            set(bridge, "mGetEntityItem", accessible(
                    FakeEntityItem.class.getDeclaredMethod(names.methodGetEntityItem)));
            set(bridge, "mGetItem", getItem);
            set(bridge, "fStackSize", accessible(FakeStack.class.getDeclaredField("size")));
            set(bridge, "fItem", stackItem);
            set(bridge, "fItemRegistry", registryField);
            set(bridge, "mRegistryName", registryName);

            List<EspTarget> targets = bridge.itemTargets();
            assertEquals(2, targets.size());
            EspTarget first = targets.get(0);
            assertEquals(5, first.count);
            assertFalse(bridge.itemTargets(true).get(0).lineOfSight);
            assertTrue(first.lineOfSight);
            assertEquals("Diamond Sword", first.name);
            assertEquals("diamond_sword", first.id);
            assertEquals(2.0, first.x);
            assertEquals(3.0, first.y);
            assertEquals(-4.0, first.z);
            assertEquals(0.25, first.width);
            assertEquals(0.25, first.height);
            assertEquals(0.0, first.health);
            assertFalse(first.player);

            EspTarget fallback = targets.get(1);
            assertEquals("Item", fallback.name);
            assertEquals("item", fallback.id);
            assertEquals(5.0, fallback.x);

            // Exercise the mapped ItemStack.getItem fallback when the item field is unavailable.
            set(bridge, "fItem", null);
            targets = bridge.itemTargets();
            assertEquals("diamond_sword", targets.get(0).id);
        }
    }

    @Test
    void storageTargetsReadsWorldTileListAndClassifiesStorageBlocks() throws Exception {
        for (CbNames names : BUILDS) {
            FakeMc mc = new FakeMc();
            FakeEntity self = new FakeEntity(0, 0, 0);
            FakeWorld world = new FakeWorld();
            FakeChest chest = new FakeChest(4, 5, 6);
            FakeEnderChest ender = new FakeEnderChest(7, 8, 9);
            FakeFurnace furnace = new FakeFurnace(0, 1, 2);
            FakeDropper dropper = new FakeDropper(10, 11, 12);
            FakeHopper hopper = new FakeHopper(1, 4, 9);
            FakeBeacon beacon = new FakeBeacon(3, 4, 5);
            FakeTile unknown = new FakeTile(2, 2, 2);
            FakeNoPos noPos = new FakeNoPos();
            world.setTiles(Arrays.<Object>asList(unknown, chest, ender, furnace, dropper,
                    hopper, beacon, noPos, null));
            mc.player = self;
            mc.world = world;

            CbBridge bridge = bridge(mc, names);
            set(bridge, "fTileEntityPos", accessible(FakeTile.class.getDeclaredField("pos")));
            set(bridge, "tileChestType", FakeChest.class);
            set(bridge, "tileEnderChestType", FakeEnderChest.class);
            set(bridge, "tileFurnaceType", FakeFurnace.class);
            set(bridge, "tileHopperType", FakeHopper.class);
            set(bridge, "tileDispenserType", FakeDispenser.class);
            set(bridge, "tileDropperType", FakeDropper.class);
            set(bridge, "tileBrewingStandType", FakeBrewingStand.class);
            set(bridge, "tileBeaconType", FakeBeacon.class);

            set(bridge, "fScreen", accessible(FakeMc.class.getDeclaredField("screen")));
            set(bridge, "fOpenContainer", accessible(FakeEntity.class.getDeclaredField("container")));
            set(bridge, "fPlayerContainer", accessible(FakeEntity.class.getDeclaredField("inventory")));
            class Container { Object tile; }
            Container open = new Container();
            open.tile = chest;
            self.container = open;
            assertFalse(bridge.storageTargets().get(0).opened);
            mc.screen = new Object();
            List<EspTarget> targets = bridge.storageTargets();
            assertTrue(targets.get(0).opened);
            assertFalse(targets.get(1).opened);
            assertEquals(6, targets.size());
            assertStorage(targets.get(0), "Chest", "minecraft:chest", 4.5, 5.5, 6.5);
            assertStorage(targets.get(1), "Ender Chest", "minecraft:ender_chest", 7.5, 8.5, 9.5);
            assertStorage(targets.get(2), "Furnace", "minecraft:furnace", 0.5, 1.5, 2.5);
            assertStorage(targets.get(3), "Dropper", "minecraft:dropper", 10.5, 11.5, 12.5);
            assertStorage(targets.get(4), "Hopper", "minecraft:hopper", 1.5, 4.5, 9.5);
            assertStorage(targets.get(5), "Beacon", "minecraft:beacon", 3.5, 4.5, 5.5);
        }
    }

    @Test
    void armorUsesVanillaIdsAndCorrectSlotOrder() {
        assertEquals(8, CbBridge.armorDefense(311, 2));
        assertEquals(3, CbBridge.armorDefense(313, 0));
        assertEquals(-1, CbBridge.armorDefense(313, 3));
        assertEquals(-1, CbBridge.armorDefense(1, 0));
    }

    @Test
    void projectileTargetsClassifiesVerifiedProjectileHierarchy() throws Exception {
        for (CbNames names : BUILDS) {
            FakeMc mc = new FakeMc();
            FakeWorld world = new FakeWorld();
            FakeEntity self = new FakeEntity(0, 0, 0);
            world.setEntities(Arrays.<Object>asList(self,
                    new FakeArrow(1, 2, 3),
                    new FakeArrowChild(4, 5, 6),
                    new FakeFireball(1, 2, 4),
                    new FakeSnowball(1, 1, 1),
                    new FakeEgg(2, 2, 2),
                    new FakeEnderPearl(3, 3, 3),
                    new FakeEntity(9, 9, 9)));
            mc.player = self;
            mc.world = world;

            CbBridge bridge = bridge(mc, names);
            set(bridge, "fireballType", FakeFireball.class);
            set(bridge, "arrowType", FakeArrow.class);
            set(bridge, "snowballType", FakeSnowball.class);
            set(bridge, "eggType", FakeEgg.class);
            set(bridge, "enderPearlType", FakeEnderPearl.class);

            List<EspTarget> targets = bridge.projectileTargets();
            assertEquals(6, targets.size());
            assertEquals(Arrays.asList("Arrow", "Arrow", "Fireball", "Snowball", "Egg", "Ender Pearl"),
                    Arrays.asList(targets.get(0).name, targets.get(1).name,
                            targets.get(2).name, targets.get(3).name, targets.get(4).name, targets.get(5).name));
            EspTarget arrow = targets.get(0);
            assertEquals(1.0, arrow.x);
            assertEquals(2.0, arrow.y);
            assertEquals(3.0, arrow.z);
            assertEquals(0.5, arrow.width);
            assertEquals(0.5, arrow.height);
            assertTrue(arrow.finite());
            for (EspTarget target : targets) {
                assertFalse(target.player);
                assertTrue(target.finite());
                assertTrue(target.distance > 0);
            }
        }
    }

    @Test
    void scoreboardLinesReadsSidebarObjectiveAndSortsScores() throws Exception {
        for (CbNames names : BUILDS) {
            FakeMc mc = new FakeMc();
            FakeWorld world = new FakeWorld();
            FakeScoreboard scoreboard = new FakeScoreboard();
            scoreboard.objective = new FakeObjective("Objective Title");
            scoreboard.scores = Arrays.asList(new FakeScore("Bob", 5), new FakeScore("Alice", 10));
            world.setScoreboard(scoreboard);
            mc.player = new FakeEntity(0, 0, 0);
            mc.world = world;

            CbBridge bridge = bridge(mc, names);
            set(bridge, "mGetObjectiveInDisplaySlot", accessible(
                    FakeScoreboard.class.getDeclaredMethod("objective", int.class)));
            set(bridge, "mGetSortedScores", accessible(
                    FakeScoreboard.class.getDeclaredMethod("scores", FakeObjective.class)));
            set(bridge, "mObjectiveDisplayName", accessible(
                    FakeObjective.class.getDeclaredMethod("title")));
            set(bridge, "mScorePlayerName", accessible(
                    FakeScore.class.getDeclaredMethod("name")));
            set(bridge, "mScorePoints", accessible(
                    FakeScore.class.getDeclaredMethod("points")));

            ScoreboardModule module = new ScoreboardModule();
            RootState.get().modules().register(module);
            module.setEnabled(true);
            try {
                assertEquals(Arrays.asList("Objective Title", "Alice: 10", "Bob: 5"),
                        bridge.scoreboardLines());
                scoreboard.objective = null;
                assertTrue(bridge.scoreboardLines().isEmpty());
            } finally {
                RootState.get().modules().unregister("scoreboard");
            }
        }
    }

    private static void assertStorage(EspTarget target, String name, String id,
                                      double x, double y, double z) {
        assertNotNull(target);
        assertEquals(name, target.name);
        assertEquals(id, target.id);
        assertEquals(x, target.x);
        assertEquals(y, target.y);
        assertEquals(z, target.z);
        assertEquals(1.0, target.width);
        assertEquals(1.0, target.height);
        assertEquals(0.0, target.health);
        assertFalse(target.player);
    }

    private static CbBridge bridge(FakeMc mc, CbNames names) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", mc);
        set(bridge, "n", names);
        set(bridge, "fPlayer", accessible(FakeMc.class.getDeclaredField("player")));
        set(bridge, "fWorld", accessible(FakeMc.class.getDeclaredField("world")));
        set(bridge, "fPosX", accessible(FakeEntity.class.getDeclaredField("x")));
        set(bridge, "fPosY", accessible(FakeEntity.class.getDeclaredField("y")));
        set(bridge, "fPosZ", accessible(FakeEntity.class.getDeclaredField("z")));
        return bridge;
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    private static Method accessible(Method method) {
        method.setAccessible(true);
        return method;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = accessible(CbBridge.class.getDeclaredField(name));
        field.set(target, value);
    }

    static class FakeFireball extends FakeEntity {
        FakeFireball(double x, double y, double z) { super(x, y, z); }
    }

    static class FakeEntity {
        Object container, inventory;
        public double x, y, z;

        FakeEntity(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    static final class FakeMc {
        public Object screen;
        public Object player;
        public Object world;
    }

    static final class FakeWorld {
        public List<Object> IlIlIllIIllIIllIIIllllIll = new ArrayList<Object>();
        public List<Object> IlIIIIIlIIlIllIIIIllIIIll = new ArrayList<Object>();
        public List<Object> IlllIlIlIIllIlllIlIlllIIl = new ArrayList<Object>();
        public List<Object> IlIIlIlIIllIIlllIIllIlIII = new ArrayList<Object>();
        public Object IlIIIllllIIllllllIIlIIlII;
        public Object IllIIlIIllIIlIlIIllIlIIll;

        void setEntities(List<Object> entities) {
            IlIlIllIIllIIllIIIllllIll = entities;
            IlIIIIIlIIlIllIIIIllIIIll = entities;
        }

        void setTiles(List<Object> tiles) {
            IlllIlIlIIllIlllIlIlllIIl = tiles;
            IlIIlIlIIllIIlllIIllIlIII = tiles;
        }

        void setScoreboard(Object scoreboard) {
            IlIIIllllIIllllllIIlIIlII = scoreboard;
            IllIIlIIllIIlIlIIllIlIIll = scoreboard;
        }
    }

    static final class FakeEntityItem extends FakeEntity {
        final FakeStack stack;

        FakeEntityItem(double x, double y, double z, FakeStack stack) {
            super(x, y, z);
            this.stack = stack;
        }

        public FakeStack IlIIlIlIlIIlIIIIlIlIIIlll() { return stack; }
        public FakeStack IlIIllIlIIIIllllllllIIIII() { return stack; }
    }

    static final class FakeStack {
        int size = 5;
        public FakeItem item;
        final String name;

        FakeStack(FakeItem item, String name) {
            this.item = item;
            this.name = name;
        }

        public String IlIlIllllIIIllIlIlIIlIllI() { return name; }
        public String IlllIlllIlllIIlIIIlIIIIIl() { return name; }
        public FakeItem IlllIlIlIllIIIlIIllllIIll() { return item; }
        public FakeItem IlIIIllllIIlIlIllIllllIII() { return item; }
    }

    static final class FakeItem {
        public static FakeRegistry itemRegistry = new FakeRegistry();
        final String id;

        FakeItem(String id) {
            this.id = id;
        }
    }

    static final class FakeRegistry {
        public Object IllIIIIllIIlIIIllIIllIlll(Object item) {
            return item instanceof FakeItem ? ((FakeItem) item).id : null;
        }

        public Object IllllIllIIIlIlIIllllIIllI(Object item) {
            return item instanceof FakeItem ? ((FakeItem) item).id : null;
        }
    }

    static class FakeTile {
        public FakePos pos;

        FakeTile(int x, int y, int z) {
            this.pos = new FakePos(x, y, z);
        }

        FakeTile() {
        }
    }

    static final class FakePos {
        private final int x, y, z;

        FakePos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public int IlIlllIlIlIIIIIIllIIIllll() { return x; }
        public int IlIIIIlIIlIlIlIllllIlIllI() { return y; }
        public int IlIIIllIlIlIlllIlIlIIllII() { return z; }
        public int IlIIIIIIIlIIIlIlIIIlIIllI() { return x; }
        public int IlIlllIIIIIIlllIllIlIIIll() { return y; }
        public int IlIllllIllIIIIIIIlllIlIlI() { return z; }
    }

    static final class FakeChest extends FakeTile {
        FakeChest(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeEnderChest extends FakeTile {
        FakeEnderChest(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeFurnace extends FakeTile {
        FakeFurnace(int x, int y, int z) { super(x, y, z); }
    }

    static class FakeDispenser extends FakeTile {
        FakeDispenser(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeDropper extends FakeDispenser {
        FakeDropper(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeHopper extends FakeTile {
        FakeHopper(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeBeacon extends FakeTile {
        FakeBeacon(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeBrewingStand extends FakeTile {
        FakeBrewingStand(int x, int y, int z) { super(x, y, z); }
    }

    static final class FakeNoPos {
    }

    static class FakeArrow extends FakeEntity {
        FakeArrow(double x, double y, double z) { super(x, y, z); }
    }

    static final class FakeArrowChild extends FakeArrow {
        FakeArrowChild(double x, double y, double z) { super(x, y, z); }
    }

    static final class FakeSnowball extends FakeEntity {
        FakeSnowball(double x, double y, double z) { super(x, y, z); }
    }

    static final class FakeEgg extends FakeEntity {
        FakeEgg(double x, double y, double z) { super(x, y, z); }
    }

    static final class FakeEnderPearl extends FakeEntity {
        FakeEnderPearl(double x, double y, double z) { super(x, y, z); }
    }

    static final class FakeScoreboard {
        FakeObjective objective;
        List<FakeScore> scores = Collections.emptyList();

        public FakeObjective objective(int slot) {
            assertEquals(1, slot);
            return objective;
        }

        public List<FakeScore> scores(FakeObjective objective) {
            return scores;
        }
    }

    static final class FakeObjective {
        final String title;

        FakeObjective(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    static final class FakeScore {
        final String name;
        final int points;

        FakeScore(String name, int points) {
            this.name = name;
            this.points = points;
        }

        public String name() {
            return name;
        }

        public int points() {
            return points;
        }
    }
}
