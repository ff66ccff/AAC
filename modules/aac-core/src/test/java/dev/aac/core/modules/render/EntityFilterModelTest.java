package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests filtering, ordering, and summary operations for entity targets. */
final class EntityFilterModelTest {
    @Test
    void filtersNullAndOutOfRangeTargetsAndReturnsImmutableCopy() {
        EntityFilterModel model = new EntityFilterModel();
        EntityFilterModel.Target near = target("near", true, 2.0);
        List<EntityFilterModel.Target> result = model.filter(Arrays.asList(
                target("far", false, 65.0), null, near));

        assertEquals(1, result.size());
        assertTrue(result.get(0) == near);
        assertThrows(UnsupportedOperationException.class, result::clear);
    }

    @Test
    void sortsByDistanceStablyAndCanPreserveInputOrder() {
        EntityFilterModel model = new EntityFilterModel();
        EntityFilterModel.Target firstTie = target("first", false, 3.0);
        EntityFilterModel.Target farther = target("farther", false, 8.0);
        EntityFilterModel.Target secondTie = target("second", false, 3.0);
        List<EntityFilterModel.Target> sorted = model.filter(
                Arrays.asList(firstTie, farther, secondTie));

        assertTrue(sorted.get(0) == firstTie);
        assertTrue(sorted.get(1) == secondTie);
        assertTrue(sorted.get(2) == farther);

        model.setSortByDistance(false);
        List<EntityFilterModel.Target> originalOrder = model.filter(
                Arrays.asList(firstTie, farther, secondTie));
        assertTrue(originalOrder.get(0) == firstTie);
        assertTrue(originalOrder.get(1) == farther);
        assertTrue(originalOrder.get(2) == secondTie);
    }

    @Test
    void playersOnlyAndSummaryMethodsIgnoreNullEntries() {
        EntityFilterModel model = new EntityFilterModel();
        List<EntityFilterModel.Target> targets = Arrays.asList(
                target("mob", false, 5.0), null, target("player-a", true, 9.0),
                target("player-b", true, 2.5));

        assertEquals(2, model.countPlayers(targets));
        assertEquals(2.5, model.nearestDistance(targets), 0.0);
        model.setPlayersOnly(true);
        List<EntityFilterModel.Target> filtered = model.filter(targets);
        assertEquals(2, filtered.size());
        assertTrue(filtered.get(0).player);
        assertTrue(filtered.get(1).player);
    }

    @Test
    void handlesNullListsAndClampsDistance() {
        EntityFilterModel model = new EntityFilterModel();
        assertTrue(model.filter(null).isEmpty());
        assertEquals(0, model.countPlayers(null));
        assertEquals(-1.0, model.nearestDistance(null), 0.0);

        model.setMaxDistance(-4.0);
        assertEquals(1, model.filter(Arrays.asList(target("one", false, 1.0),
                target("two", false, 1.01))).size());
        model.setMaxDistance(500.0);
        assertEquals(1, model.filter(Arrays.asList(target("edge", false, 256.0),
                target("outside", false, 256.01))).size());
    }

    @Test
    void targetNormalizesNameAndNegativeDistance() {
        EntityFilterModel.Target target = new EntityFilterModel.Target(null, false, -3.0,
                1.0, 2.0, 3.0);
        assertEquals("", target.name);
        assertEquals(0.0, target.distance, 0.0);
    }

    @Test
    void nearestDistancePreservesInfiniteDistanceWhenTargetExists() {
        EntityFilterModel model = new EntityFilterModel();
        assertEquals(Double.POSITIVE_INFINITY,
                model.nearestDistance(Arrays.asList(target("infinite", false,
                        Double.POSITIVE_INFINITY))));
    }

    private static EntityFilterModel.Target target(String name, boolean player, double distance) {
        return new EntityFilterModel.Target(name, player, distance, 0.0, 0.0, 0.0);
    }
}
