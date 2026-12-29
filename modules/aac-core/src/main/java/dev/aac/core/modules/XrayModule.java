package dev.aac.core.modules;

import dev.aac.core.modules.render.XrayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures block visibility for X-ray rendering. */
public final class XrayModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "NORMAL", "CAVE", "CUSTOM"));
    private final Setting opacity = add(Setting.number("opacity", 0.25, 0.0, 1.0, 0.05));
    private final Setting showAll = add(Setting.bool("show_all", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "xray";
    }

    /** Returns whether the given block should be rendered by the enabled module. */
    public boolean shouldShow(String blockId, boolean isOpaqueBlock) {
        if (!isEnabled()) {
            return false;
        }
        if (showAll.asBool()) {
            return true;
        }
        return XrayModel.isVisible(blockId, isOpaqueBlock, true);
    }
}
