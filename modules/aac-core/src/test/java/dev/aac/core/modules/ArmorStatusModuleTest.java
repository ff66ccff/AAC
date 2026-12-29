package dev.aac.core.modules;

import dev.aac.core.modules.hud.ArmorStatusModel;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ArmorStatusModuleTest {
    @Test
    void mapsEachModeToTheModelLineOptions() {
        ArmorStatusModule module = new ArmorStatusModule();
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET,
                "Helmet", 50, 100));
        module.setEnabled(true);

        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(model.lines(true, true), module.lines(model));

        module.setting("mode").setMode("PERCENT");
        assertEquals(model.lines(true, false), module.lines(model));

        module.setting("mode").setMode("BAR");
        assertEquals(model.lines(false, true), module.lines(model));

        module.setting("mode").setMode("BOTH");
        assertEquals(model.lines(true, true), module.lines(model));
    }

    @Test
    void returnsNoLinesWhenDisabledOrModelIsNull() {
        ArmorStatusModule module = new ArmorStatusModule();
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET,
                "Helmet", 50, 100));

        assertEquals(Collections.emptyList(), module.lines(model));
        module.setEnabled(true);
        assertEquals(Collections.emptyList(), module.lines(null));
    }
}
