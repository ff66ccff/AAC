package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EspTargetCollectionTest {
    private final NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);

    @Test
    void extractsDroppedItemNameAndCoordinates() {
        List<EspTarget> targets = VanillaBridge.itemTargetsFrom(Collections.singletonList(
                new FakeEntityItem(2.0, 3.0, -4.0, "Diamond")), names);

        assertEquals(1, targets.size());
        EspTarget target = targets.get(0);
        assertEquals(12, target.count);
        assertEquals("Diamond", target.name);
        assertEquals(2.0, target.x);
        assertEquals(3.0, target.y);
        assertEquals(-4.0, target.z);
        assertEquals(0.25, target.width);
        assertEquals(0.0, target.health);
        assertFalse(target.player);
        assertEquals("diamond", target.id);
    }

    @Test
    void itemScanIsBoundedAndIgnoresOtherEntities() {
        List<Object> entities = new ArrayList<>();
        entities.add(new Object());
        for (int i = 0; i < 300; i++) entities.add(new FakeEntityItem(i, 0, 0, "Item " + i));

        List<EspTarget> targets = VanillaBridge.itemTargetsFrom(entities, names);

        assertEquals(255, targets.size()); // at most 256 inspected world entries
    }

    @Test
    void extractsSupportedStorageAtBlockCenters() {
        List<Object> tiles = new ArrayList<>();
        tiles.add(new FakeTileEntityChest(4, 5, 6));
        tiles.add(new FakeTileEntityFurnace(0, 1, 2));
        tiles.add(new FakeTileEntity(0, 0, 0));
        tiles.add(new FakeTileEntityChestWithoutPosition());

        List<EspTarget> targets = VanillaBridge.storageTargetsFrom(tiles, names);

        assertEquals(2, targets.size());
        assertTrue(targets.get(0).opened);
        assertFalse(targets.get(1).opened);
        assertEquals("Chest", targets.get(0).name);
        assertEquals(4.5, targets.get(0).x);
        assertEquals(5.5, targets.get(0).y);
        assertEquals(6.5, targets.get(0).z);
        assertEquals("Furnace", targets.get(1).name);
        assertEquals(1.0, targets.get(0).width);
        assertEquals(0.0, targets.get(0).health);
        assertFalse(targets.get(0).player);
        assertEquals("minecraft:chest", targets.get(0).id);
        assertEquals("minecraft:furnace", targets.get(1).id);
    }

    @Test
    void nullAndBrokenInputsAreSafe() {
        assertTrue(VanillaBridge.itemTargetsFrom(null, names).isEmpty());
        assertTrue(VanillaBridge.storageTargetsFrom(null, names).isEmpty());
        List<EspTarget> brokenItem = VanillaBridge.itemTargetsFrom(
                Collections.singletonList(new BrokenEntityItem()), names);
        assertEquals(1, brokenItem.size());
        assertEquals("Item", brokenItem.get(0).name);
        assertTrue(VanillaBridge.storageTargetsFrom(Collections.singletonList(new FakeTileEntityChestWithoutPosition()), names).isEmpty());
        assertNotNull(VanillaBridge.itemTargetsFrom(Collections.singletonList(new Object()), names));
    }

    static class FakeEntityItem {
        double posX, posY, posZ;
        private final String label;
        FakeEntityItem(double x, double y, double z, String label) {
            this.posX = x; this.posY = y; this.posZ = z; this.label = label;
        }
        public FakeStack getEntityItem() { return new FakeStack(label); }
    }

    static final class BrokenEntityItem {
        double posX, posY, posZ;
        public FakeStack getEntityItem() { throw new IllegalStateException("gone"); }
    }

    static final class FakeStack {
        int stackSize = 12;
        private final String label;
        FakeStack(String label) { this.label = label; }
        public String getDisplayName() { return label; }
    }

    static class FakeTileEntity {
        private final FakeBlockPos pos;
        FakeTileEntity(int x, int y, int z) { pos = new FakeBlockPos(x, y, z); }
    }
    static final class FakeTileEntityChest extends FakeTileEntity {
        float lidAngle = 0.5f;
        FakeTileEntityChest(int x, int y, int z) { super(x, y, z); }
    }
    static final class FakeTileEntityFurnace extends FakeTileEntity {
        FakeTileEntityFurnace(int x, int y, int z) { super(x, y, z); }
    }
    static final class FakeTileEntityChestWithoutPosition {
    }
    static final class FakeBlockPos {
        private final int x, y, z;
        FakeBlockPos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
        public int getX() { return x; }
        public int getY() { return y; }
        public int getZ() { return z; }
    }
}
