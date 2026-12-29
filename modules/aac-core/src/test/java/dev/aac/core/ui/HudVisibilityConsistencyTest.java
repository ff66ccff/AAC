package dev.aac.core.ui;

import dev.aac.core.modules.Modules;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks HUD visibility against the widget registry, editor constants and built-in modules. */
class HudVisibilityConsistencyTest {
    @Test
    void mappingsCoverExactlyTheRegisteredWidgets() {
        Set<String> widgetIds = new HashSet<String>(HudWidgetRegistry.ids());
        assertEquals(widgetIds, HudVisibilityModel.allMappings().keySet());
    }

    @Test
    void everyMappingReferencesABuiltInModule() {
        Set<String> moduleIds = new HashSet<String>(Modules.ids());
        for (Map.Entry<String, String> mapping : HudVisibilityModel.allMappings().entrySet()) {
            assertTrue(moduleIds.contains(mapping.getValue()), "Unknown module in " + mapping);
        }
    }

    @Test
    void everyEditorWidgetConstantHasAMapping() throws IllegalAccessException {
        Set<String> mappedIds = HudVisibilityModel.allMappings().keySet();
        for (Field field : HudEditorState.class.getFields()) {
            int modifiers = field.getModifiers();
            if (field.getType() == String.class && Modifier.isStatic(modifiers)
                    && Modifier.isFinal(modifiers)) {
                assertTrue(mappedIds.contains(field.get(null)), "Missing mapping for " + field.getName());
            }
        }
    }

    @Test
    void editorShowsEveryWidgetRegardlessOfModuleState() {
        for (String widgetId : HudWidgetRegistry.ids()) {
            assertTrue(HudVisibilityModel.visible(widgetId, true, id -> false), widgetId);
            assertTrue(HudVisibilityModel.visible(widgetId, true, id -> true), widgetId);
        }
    }

    @Test
    void outsideEditorEveryWidgetFollowsItsModuleState() {
        for (String widgetId : HudWidgetRegistry.ids()) {
            assertTrue(HudVisibilityModel.visible(widgetId, false, id -> true), widgetId);
            assertFalse(HudVisibilityModel.visible(widgetId, false, id -> false), widgetId);
            String moduleId = HudVisibilityModel.allMappings().get(widgetId);
            assertTrue(HudVisibilityModel.visible(widgetId, false, moduleId::equals), widgetId);
        }
    }

    @Test
    void unknownWidgetStaysHiddenInBothModes() {
        assertFalse(HudVisibilityModel.visible("unknown_widget", true, id -> true));
        assertFalse(HudVisibilityModel.visible("unknown_widget", false, id -> true));
    }
}
