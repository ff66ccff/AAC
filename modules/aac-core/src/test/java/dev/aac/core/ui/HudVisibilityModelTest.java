package dev.aac.core.ui;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudVisibilityModelTest {
    @Test
    void mapsEveryRegisteredWidgetToItsModule() {
        Map<String, String> expected = new LinkedHashMap<String, String>();
        expected.put("watermark", "watermark");
        expected.put("coords", "coords_fps");
        expected.put("potions", "potion_status");
        expected.put("armor", "armor_status");
        expected.put("arraylist", "text_gui");
        expected.put("keystrokes", "keystrokes");
        expected.put("target_info", "target_indicator");
        expected.put("radar", "radar");
        expected.put("clock", "clock");
        expected.put("compass", "compass");
        expected.put("reach_display", "reach_display");
        expected.put("duel_info", "duel_info");
        expected.put("friends", "friends");
        expected.put("scoreboard", "scoreboard");

        assertEquals(expected, HudVisibilityModel.allMappings());
        assertEquals(14, HudVisibilityModel.allMappings().size());
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            assertEquals(entry.getValue(), HudVisibilityModel.moduleFor(entry.getKey()));
        }
        assertThrows(UnsupportedOperationException.class,
                () -> HudVisibilityModel.allMappings().clear());
    }

    @Test
    void unknownAndNullWidgetsHaveNoModuleAndAreNeverVisible() {
        assertNull(HudVisibilityModel.moduleFor("missing"));
        assertNull(HudVisibilityModel.moduleFor(null));
        assertFalse(HudVisibilityModel.visible("missing", true, id -> true));
        assertFalse(HudVisibilityModel.visible(null, true, id -> true));
        assertFalse(HudVisibilityModel.visible("missing", false, id -> true));
    }

    @Test
    void editorShowsRegisteredWidgetsWithoutCheckingModuleState() {
        assertTrue(HudVisibilityModel.visible("watermark", true, id -> false));
    }

    @Test
    void nonEditorVisibilityFollowsBackingModuleState() {
        assertTrue(HudVisibilityModel.visible("coords", false,
                id -> "coords_fps".equals(id)));
        assertFalse(HudVisibilityModel.visible("coords", false, id -> false));
    }
}
