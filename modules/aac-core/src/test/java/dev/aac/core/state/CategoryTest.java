package dev.aac.core.state;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CategoryTest {

    @Test
    void byIdResolvesKnownIdsOnly() {
        assertEquals(Category.COMBAT, Category.byId("combat"));
        assertEquals(Category.HUD, Category.byId("HUD"));
        assertEquals(Category.INVENTORY, Category.byId("inventory"));
        assertNull(Category.byId("unknown"));
        assertNull(Category.byId(null));
    }

    @Test
    void labelKeysAndOrderedList() {
        assertEquals("combat", Category.COMBAT.id());
        assertEquals("category.render", Category.RENDER.labelKey());
        assertEquals(Arrays.asList(Category.COMBAT, Category.MOVEMENT, Category.RENDER, Category.WORLD,
                Category.INVENTORY, Category.HUD), Category.ordered());
        List<Category> ordered = Category.ordered();
        try {
            ordered.add(Category.HUD);
        } catch (UnsupportedOperationException expected) {
            // expected: unmodifiable
        }
        assertEquals(6, Category.ordered().size());
    }
}
