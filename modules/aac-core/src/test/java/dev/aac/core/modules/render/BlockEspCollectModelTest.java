package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockEspCollectModelTest {
    @Test
    void whitelistUsesCaseInsensitiveSubstringMatchesAndCanBeCleared() {
        BlockEspCollectModel model = new BlockEspCollectModel();
        assertTrue(model.matches("minecraft:stone"));
        assertFalse(model.matches(null));
        assertFalse(model.matches("  "));

        model.setWhitelist(" ORE,  minecraft:stone,ore,, ");
        assertTrue(model.matches("minecraft:iron_ore"));
        assertTrue(model.matches("MINECRAFT:STONE"));
        assertFalse(model.matches("minecraft:dirt"));

        model.setWhitelist(" , ");
        assertTrue(model.matches("minecraft:dirt"));
    }

    @Test
    void collectFiltersByDistanceAndSortsByDistanceThenCoordinatesAndId() {
        BlockEspCollectModel model = new BlockEspCollectModel();
        model.setMaxDistance(2.0D);
        BlockEspCollectModel.Block samePositionZ = new BlockEspCollectModel.Block("zeta", 1, 0, 0);
        BlockEspCollectModel.Block samePositionA = new BlockEspCollectModel.Block("alpha", 1, 0, 0);
        BlockEspCollectModel.Block nearerX = new BlockEspCollectModel.Block("stone", 0, 0, 0);
        BlockEspCollectModel.Block tooFar = new BlockEspCollectModel.Block("dirt", 3, 0, 0);

        List<BlockEspCollectModel.Hit> hits = model.collect(
                Arrays.asList(samePositionZ, tooFar, samePositionA, nearerX), 0.5D, 0.5D, 0.5D);

        assertEquals(3, hits.size());
        assertSame(nearerX, hits.get(0).block);
        assertSame(samePositionA, hits.get(1).block);
        assertSame(samePositionZ, hits.get(2).block);
        assertEquals(0.0D, hits.get(0).distance, 0.000001D);
    }

    @Test
    void equalDistanceHitsUseLexicographicCoordinates() {
        BlockEspCollectModel model = new BlockEspCollectModel();
        BlockEspCollectModel.Block xFirst = new BlockEspCollectModel.Block("a", -1, 0, 0);
        BlockEspCollectModel.Block yNext = new BlockEspCollectModel.Block("b", 0, -1, 0);
        BlockEspCollectModel.Block zLast = new BlockEspCollectModel.Block("c", 0, 0, -1);

        List<BlockEspCollectModel.Hit> hits = model.collect(
                Arrays.asList(zLast, yNext, xFirst), 0.5D, 0.5D, 0.5D);

        assertEquals(3, hits.size());
        assertSame(xFirst, hits.get(0).block);
        assertSame(yNext, hits.get(1).block);
        assertSame(zLast, hits.get(2).block);
        assertEquals(hits.get(0).distance, hits.get(1).distance, 0.000001D);
        assertEquals(hits.get(1).distance, hits.get(2).distance, 0.000001D);
    }

    @Test
    void collectAppliesLimitAndReturnsEmptyListForNullInput() {
        BlockEspCollectModel model = new BlockEspCollectModel();
        model.setMaxBlocks(2);
        List<BlockEspCollectModel.Block> blocks = Arrays.asList(
                new BlockEspCollectModel.Block("a", 2, 0, 0),
                new BlockEspCollectModel.Block("b", 0, 0, 0),
                new BlockEspCollectModel.Block("c", 1, 0, 0));

        assertEquals(2, model.collect(blocks, 0.5D, 0.5D, 0.5D).size());
        assertTrue(model.collect(null, 0.0D, 0.0D, 0.0D).isEmpty());
        assertTrue(model.collect(Collections.<BlockEspCollectModel.Block>emptyList(),
                0.0D, 0.0D, 0.0D).isEmpty());
    }

    @Test
    void settersClampMaximumBlocksAndDistance() {
        BlockEspCollectModel model = new BlockEspCollectModel();
        List<BlockEspCollectModel.Block> blocks = Arrays.asList(
                new BlockEspCollectModel.Block("a", 0, 0, 0),
                new BlockEspCollectModel.Block("b", 1, 0, 0),
                new BlockEspCollectModel.Block("c", 2, 0, 0));

        model.setMaxBlocks(0);
        assertEquals(1, model.collect(blocks, 0.5D, 0.5D, 0.5D).size());
        model.setMaxBlocks(5000);
        List<BlockEspCollectModel.Block> manyBlocks = new ArrayList<BlockEspCollectModel.Block>();
        for (int i = 0; i < 1025; i++) {
            manyBlocks.add(new BlockEspCollectModel.Block("stone", 0, 0, 0));
        }
        assertEquals(1024, model.collect(manyBlocks, 0.5D, 0.5D, 0.5D).size());

        model.setMaxDistance(0.0D);
        assertEquals(2, model.collect(blocks, 0.5D, 0.5D, 0.5D).size());
        model.setMaxDistance(500.0D);
        List<BlockEspCollectModel.Block> distanceBlocks = Arrays.asList(
                new BlockEspCollectModel.Block("near", 0, 0, 0),
                new BlockEspCollectModel.Block("edge", 256, 0, 0),
                new BlockEspCollectModel.Block("outside", 257, 0, 0));
        assertEquals(2, model.collect(distanceBlocks, 0.5D, 0.5D, 0.5D).size());
    }
}
