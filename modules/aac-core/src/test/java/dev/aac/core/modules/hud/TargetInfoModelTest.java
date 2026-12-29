package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class TargetInfoModelTest {
    @Test
    void beginSameNameKeepsStatisticsAndDifferentNameClearsThem() {
        TargetInfoModel model = new TargetInfoModel();
        model.begin("Steve");
        model.onHit(0L);
        model.onTakenDamage(0L);
        model.begin("Steve");
        assertEquals(1, model.snapshot(0L).hits);
        assertEquals(1, model.snapshot(0L).takenHits);

        model.begin("Alex");
        TargetInfoModel.Snapshot snapshot = model.snapshot(0L);
        assertEquals("Alex", snapshot.name);
        assertEquals(0, snapshot.hits);
        assertEquals(0, snapshot.takenHits);
    }

    @Test
    void comboResetsAfterOneSecond() {
        TargetInfoModel model = new TargetInfoModel();
        model.begin("Steve");
        model.onHit(0L);
        model.onHit(500000000L);
        model.onHit(900000000L);
        assertEquals(3, model.snapshot(900000000L).combo);

        model.onHit(2100000000L);
        TargetInfoModel.Snapshot snapshot = model.snapshot(2100000000L);
        assertEquals(4, snapshot.hits);
        assertEquals(1, snapshot.combo);
    }

    @Test
    void cpsUsesASlidingOneSecondWindow() {
        TargetInfoModel model = new TargetInfoModel();
        model.begin("Steve");
        model.onHit(0L);
        model.onHit(500000000L);
        model.onHit(1500000000L);

        assertEquals(2.0, model.snapshot(1500000000L).cps);
        assertEquals(1.0, model.snapshot(2100000000L).cps);
    }

    @Test
    void linesRespectSwitchesAndHealth() {
        TargetInfoModel model = new TargetInfoModel();
        model.begin("Steve");
        model.setTargetHealth(19.25);
        model.onHit(0L);
        model.onTakenDamage(0L);
        List<String> lines = model.lines(model.snapshot(0L));
        assertEquals(Arrays.asList(
                "Target: Steve",
                "Health: 19.3",
                "Hits: 1",
                "Combo: 1",
                "CPS: 1.0",
                "Armor: --",
                "Distance: --",
                "Taken: 1"), lines);

        model.setShowHealth(false);
        model.setShowCps(false);
        model.setShowArmor(false);
        model.setShowDistance(false);
        assertEquals(Arrays.asList("Target: Steve", "Hits: 1", "Combo: 1", "Taken: 1"),
                model.lines(model.snapshot(0L)));
    }

    @Test
    void noTargetSnapshotAndLinesAreEmptyState() {
        TargetInfoModel model = new TargetInfoModel();
        TargetInfoModel.Snapshot snapshot = model.snapshot(0L);
        assertNull(snapshot.name);
        assertEquals(0, snapshot.hits);
        assertEquals(0.0, snapshot.cps);
        assertEquals(Arrays.asList("No target"), model.lines(snapshot));

        model.begin("Steve");
        model.end();
        assertEquals(Arrays.asList("No target"), model.lines(model.snapshot(0L)));
    }

    @Test
    void healthDefaultsToPlaceholderAndScaleIsClamped() {
        TargetInfoModel model = new TargetInfoModel();
        model.begin("Steve");
        assertEquals("Health: --", model.lines(model.snapshot(0L)).get(1));
        model.setScale(3.0);
        assertEquals(2.0, model.scale());
        model.setScale(0.1);
        assertEquals(0.5, model.scale());
    }
}

