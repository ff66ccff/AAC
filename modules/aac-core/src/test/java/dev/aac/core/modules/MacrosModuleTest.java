package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests macro settings, key lookup and chat expansion. */
class MacrosModuleTest {
    private final MacrosModule module = new MacrosModule();

    @Test
    void registersHudModuleAndDefaults() {
        assertEquals("macros", module.id());
        assertEquals(Category.HUD, module.category());
        Setting max = module.setting("max");
        assertEquals(32, max.asInt());
        assertEquals(1, max.min());
        assertEquals(64, max.max());
        assertEquals(1, max.step());
        assertTrue(module.setting("expand_chat").asBool());
        assertEquals("/", module.setting("prefix").asText());
    }

    @Test
    void keyLookupUsesFirstBindingAndTracksReplacements() {
        module.add("home", "/warp home", 21);
        module.add("spawn", "/warp spawn", 21);
        assertEquals("home", module.byKey(21).name);

        module.add("home", "/base", 22);
        assertEquals("spawn", module.byKey(21).name);
        assertEquals("/base", module.byKey(22).command);
        assertNull(module.byKey(99));
    }

    @Test
    void expandsMatchingCommandsAndPreservesOtherLines() {
        module.add("home", "/warp home", 21);
        assertEquals(Arrays.asList("/warp home", "hello", "", "/missing", ""),
                module.expand("/home extra\r\nhello\n\r/missing\r"));
        assertTrue(module.expand(null).isEmpty());
    }

    @Test
    void disablingChatPreservesLinesAndKeyBindings() {
        module.add("home", "/warp home", 21);
        module.setting("expand_chat").setBool(false);
        assertEquals(Arrays.asList("/home", "", "hello", ""),
                module.expand("/home\r\n\rhello\n"));
        assertEquals("home", module.byKey(21).name);

        module.setting("expand_chat").setBool(true);
        assertEquals(Arrays.asList("/warp home"), module.expand("/home"));
    }

    @Test
    void prefixGatesTheWholeMessageWithoutRewritingIt() {
        module.add("home", "/warp home", 21);
        assertEquals(Arrays.asList("hello", "/home"), module.expand("hello\n/home"));

        module.setting("prefix").setText("!");
        assertEquals(Arrays.asList("/home"), module.expand("/home"));
        assertEquals(Arrays.asList("!home", "/warp home"), module.expand("!home\n/home"));
    }

    @Test
    void shrinkingKeepsEarliestEntriesAndAllowsUpdatesAtCapacity() {
        module.add("home", "/warp home", 21);
        module.add("spawn", "/warp spawn", 22);
        module.setMax(0);
        assertEquals(1, module.setting("max").asInt());
        assertEquals("home", module.byKey(21).name);
        assertNull(module.byKey(22));

        module.add("new", "/new", 23);
        module.add("home", "/base", 24);
        assertNull(module.byKey(23));
        assertNull(module.byKey(21));
        assertEquals("/base", module.byKey(24).command);
        assertEquals(Arrays.asList("/spawn", "/base"), module.expand("/spawn\n/home"));
    }

    @Test
    void resizingAcrossThirtyTwoDropsOldBindingsAndReusesSpace() {
        module.setMax(33);
        for (int i = 1; i <= 32; i++) {
            module.add("m" + i, "value" + i, i);
        }
        module.add("extra", "original", 1);
        assertEquals("m1", module.byKey(1).name);
        module.add("extra", "   ", 99);
        assertNull(module.byKey(99));
        assertEquals(Arrays.asList("original"), module.expand("/extra"));

        module.setMax(31);
        module.setMax(33);
        assertNull(module.byKey(32));
        assertEquals(Arrays.asList("value31", "/m32", "/extra"),
                module.expand("/m31\n/m32\n/extra"));
        module.add("first", "first new", 32);
        module.add("second", "second new", 33);
        assertEquals(Arrays.asList("first new", "second new"), module.expand("/first\n/second"));
    }

    @Test
    void supportsSixtyFourMacrosAndExpandsEachLineOnlyOnce() {
        module.setMax(100);
        assertEquals(64, module.setting("max").asInt());
        for (int i = 1; i <= 65; i++) {
            module.add("m" + i, "value" + i, i);
        }
        assertEquals("m1", module.byKey(1).name);
        assertEquals("m64", module.byKey(64).name);
        assertNull(module.byKey(65));
        module.add("m1", "/m64", 101);
        module.add("m64", "/m1", 164);
        assertEquals(Arrays.asList("/m64", "value32", "value33", "/m1"),
                module.expand("/m1\n/m32\n/m33\n/m64"));

        module.setting("max").setNumber(33);
        assertNull(module.byKey(164));
        assertEquals("m33", module.byKey(33).name);
        module.resetSettings();
        assertEquals(Arrays.asList("value32", "/m33"), module.expand("/m32\n/m33"));
    }

    @Test
    void boundKeysListsDistinctKeysInInsertionOrderAcrossOverflow() {
        module.setMax(40);
        module.add("m1", "/one", 10);
        module.add("m2", "/two", 20);
        module.add("m3", "/three", 10);
        for (int i = 4; i <= 35; i++) {
            module.add("m" + i, "/v" + i, i);
        }
        assertEquals(java.util.Arrays.asList(10, 20, 4, 5), module.boundKeys().subList(0, 4));
        assertTrue(module.boundKeys().contains(35));
        module.setEnabled(true);
        module.setEnabled(false);
    }

    @Test
    void clearRemovesKeysAndCommandsWithoutResettingSettings() {
        module.setMax(40);
        for (int i = 1; i <= 40; i++) {
            module.add("m" + i, "value" + i, i);
        }
        module.clear();
        assertNull(module.byKey(1));
        assertNull(module.byKey(40));
        assertEquals(Arrays.asList("/m1", "/m40"), module.expand("/m1\n/m40"));
        assertEquals(40, module.setting("max").asInt());
    }
}
