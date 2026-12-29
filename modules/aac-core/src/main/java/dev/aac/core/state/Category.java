package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Top-level module grouping shown in the client UI. */
public enum Category {
    COMBAT("combat"),
    MOVEMENT("movement"),
    RENDER("render"),
    WORLD("world"),
    INVENTORY("inventory"),
    HUD("hud");

    private final String id;

    Category(String id) {
        this.id = id;
    }

    /** Returns the stable lowercase identifier of this category. */
    public String id() {
        return id;
    }

    /** Returns the translation key for this category's label. */
    public String labelKey() {
        return "category." + id;
    }

    /** Resolves a category by its identifier (case-insensitive), or null if unknown. */
    public static Category byId(String id) {
        if (id == null) {
            return null;
        }
        for (Category c : values()) {
            if (c.id.equalsIgnoreCase(id)) {
                return c;
            }
        }
        return null;
    }

    /** Returns all categories in declaration order. */
    public static List<Category> ordered() {
        List<Category> list = new ArrayList<Category>();
        Collections.addAll(list, values());
        return Collections.unmodifiableList(list);
    }
}
