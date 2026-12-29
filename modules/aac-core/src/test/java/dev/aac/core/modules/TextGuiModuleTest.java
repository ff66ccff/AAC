package dev.aac.core.modules;

import dev.aac.core.modules.hud.TextGuiModel;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests text HUD defaults and synchronization with the display model. */
final class TextGuiModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        TextGuiModule module = new TextGuiModule();

        assertEquals("text_gui", module.id());
        assertEquals(Category.HUD, module.category());
        assertArrayEquals(new String[] {"NORMAL", "COMPACT"}, module.setting("mode").modes());
        assertEquals("NORMAL", module.setting("mode").asModeName());
        assertFalse(module.compact());
        assertTrue(module.setting("show_category").asBool());
        assertFalse(module.setting("show_count").asBool());
        assertFalse(module.setting("reverse").asBool());
        assertEquals(0xFF7C8CFF, module.color());
    }

    @Test
    void modelAppliesCategoryAndOrderChangesIndependently() {
        TextGuiModule module = new TextGuiModule();
        List<TextGuiModel.ModuleView> views = Arrays.asList(
                new TextGuiModel.ModuleView("a", "A", "Combat", 1),
                new TextGuiModel.ModuleView("b", "B", "Movement", 2));

        assertEquals("[Combat] A", module.model().entries(views).get(0).name);
        module.setting("show_category").setBool(false);
        assertEquals("A", module.model().entries(views).get(0).name);
        module.setting("reverse").setBool(true);
        assertEquals("B", module.model().entries(views).get(0).name);
        module.resetSettings();
        assertEquals("[Combat] A", module.model().entries(views).get(0).name);
    }

    @Test
    void modelTracksCountVisibility() throws ReflectiveOperationException {
        TextGuiModule module = new TextGuiModule();
        // The model stores visibility privately and count() always returns the list size.
        Field showCount = TextGuiModel.class.getDeclaredField("showCount");
        showCount.setAccessible(true);

        assertFalse(showCount.getBoolean(module.model()));
        module.setting("show_count").setBool(true);
        assertTrue(showCount.getBoolean(module.model()));
        module.resetSettings();
        assertFalse(showCount.getBoolean(module.model()));
    }

    @Test
    void compactAndColorFollowChangesAndReset() {
        TextGuiModule module = new TextGuiModule();
        module.setting("mode").setMode("COMPACT");
        module.setting("color").setColor(0x80123456);

        assertTrue(module.compact());
        assertEquals(0x80123456, module.color());
        module.resetSettings();
        assertFalse(module.compact());
        assertEquals(0xFF7C8CFF, module.color());
    }
}
