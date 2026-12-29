package dev.aac.core.modules;

import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the potion status HUD module settings and output forwarding. */
final class PotionStatusModuleTest {
    @Test
    void hasExpectedIdentityAndDefaults() {
        PotionStatusModule module = new PotionStatusModule();

        assertEquals("potion_status", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("TEXT", module.setting("mode").asModeName());
        assertTrue(module.setting("show_duration").asBool());
        assertTrue(module.setting("ambient").asBool());
        assertEquals(1.0, module.setting("scale").asNumber());
        assertFalse(module.isEnabled());
    }

    @Test
    void disabledOrNullModelProducesNoLines() {
        PotionStatusModule module = new PotionStatusModule();
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Speed", 0, 20, false));

        assertEquals(Collections.emptyList(), module.lines(model));
        module.setEnabled(true);
        assertEquals(Collections.emptyList(), module.lines(null));
    }

    @Test
    void showDurationSettingIsPassedToModel() {
        PotionStatusModule module = new PotionStatusModule();
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Speed", 0, 20, false));
        module.setEnabled(true);

        assertEquals(Arrays.asList("Speed I 0:01"), module.lines(model));
        module.setting("show_duration").setBool(false);
        assertEquals(Arrays.asList("Speed I"), module.lines(model));
    }

    @Test
    void ambientSettingIsExposed() {
        PotionStatusModule module = new PotionStatusModule();

        assertTrue(module.showAmbient());
        module.setting("ambient").setBool(false);
        assertFalse(module.showAmbient());
    }
}