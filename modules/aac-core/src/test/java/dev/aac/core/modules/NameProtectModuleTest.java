package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameProtectModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        NameProtectModule module = new NameProtectModule();

        assertEquals("name_protect", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("You", module.setting("alias").asText());
        assertTrue(module.protectChat());
        assertTrue(module.protectTab());
    }

    @Test
    void delegatesNameReplacementUsingCurrentAlias() {
        NameProtectModule module = new NameProtectModule();
        module.setRealName("PlayerOne");

        assertEquals("You greeted You", module.protect("PlayerOne greeted PLAYERONE"));

        module.setting("alias").setText("Guest");
        assertEquals("Guest greeted Guest", module.protect("PlayerOne greeted PLAYERONE"));
    }

    @Test
    void preservesNullTextAndRealNameWhenDisabled() {
        NameProtectModule module = new NameProtectModule();
        module.setRealName("PlayerOne");

        assertNull(module.protect(null));
        module.setEnabled(true);
        module.setEnabled(false);

        assertEquals("You", module.protect("PlayerOne"));
    }

    @Test
    void chatAndTabProtectionSettingsCanBeChanged() {
        NameProtectModule module = new NameProtectModule();
        module.setting("protect_chat").setBool(false);
        module.setting("protect_tab").setBool(false);

        assertFalse(module.protectChat());
        assertFalse(module.protectTab());

        module.setting("protect_chat").setBool(true);
        module.setting("protect_tab").setBool(true);

        assertTrue(module.protectChat());
        assertTrue(module.protectTab());
    }
}
