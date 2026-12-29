package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls the inventory background blur or dim effect. */
public final class InventoryBlurModule extends AacModule {
    private static final int MODE_BLUR = 0;
    private static final int MODE_DIM = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_BLUR, "BLUR", "DIM"));
    private final Setting radius = add(Setting.number("radius", 6.0, 1.0, 20.0, 0.5));
    private final Setting opacity = add(Setting.number("opacity", 0.6, 0.0, 1.0, 0.05));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "inventory_blur";
    }

    /** Returns whether the effect should be applied to an open inventory. */
    public boolean active(boolean inventoryOpen) {
        return isEnabled() && inventoryOpen;
    }

    /** Returns the configured blur radius for blur mode, or zero in dim mode. */
    public float blurRadius() {
        return mode.asMode() == MODE_BLUR ? (float) radius.asNumber() : 0.0f;
    }

    /** Returns the configured dim alpha for dim mode, or zero in blur mode. */
    public float dimAlpha() {
        return mode.asMode() == MODE_DIM ? (float) opacity.asNumber() : 0.0f;
    }
}
