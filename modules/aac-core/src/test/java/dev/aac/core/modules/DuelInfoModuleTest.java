package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests duel information settings and model delegation. */
class DuelInfoModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        DuelInfoModule module = new DuelInfoModule();

        assertEquals("duel_info", module.id());
        assertEquals(Category.HUD, module.category());
        assertTrue(module.setting("show_health").asBool());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(Arrays.asList("LEGIT", "STATIC"),
                Arrays.asList(module.setting("mode").modes()));
    }

    @Test
    void delegatesDuelNamesAndHealthToModel() {
        DuelInfoModule module = new DuelInfoModule();
        module.setEnabled(true);
        module.begin("Alice", "Bob");
        module.setHealth(12.5, 7.0);

        assertEquals(Arrays.asList("Duel: Alice vs Bob", "You: 12.5", "Enemy: 7.0"),
                module.lines());
    }

    @Test
    void returnsNoLinesWhenDisabled() {
        DuelInfoModule module = new DuelInfoModule();
        module.begin("Alice", "Bob");

        assertEquals(Collections.emptyList(), module.lines());
    }

    @Test
    void synchronizesHealthVisibilityOnBeginAndLines() {
        DuelInfoModule module = new DuelInfoModule();
        module.setting("show_health").setBool(false);
        module.begin("Alice", "Bob");
        module.setEnabled(true);

        assertEquals(Collections.singletonList("Duel: Alice vs Bob"), module.lines());

        module.setting("show_health").setBool(true);
        assertEquals(Arrays.asList("Duel: Alice vs Bob", "You: 20.0", "Enemy: 20.0"),
                module.lines());
    }

    @Test
    void resetClearsDuelState() {
        DuelInfoModule module = new DuelInfoModule();
        module.setEnabled(true);
        module.begin("Alice", "Bob");
        module.reset();

        assertEquals(Collections.singletonList("No duel"), module.lines());
    }
}
