package dev.aac.core.modules;

import dev.aac.core.hud.KeystrokesLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Configures and provides geometry for the keystrokes HUD. */
public final class KeystrokesModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "KEY", "CPS"));
    private final Setting showCps = add(Setting.bool("show_cps", true));
    private final Setting showSpace = add(Setting.bool("show_space", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF7C8CFF));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "keystrokes";
    }

    /** Returns the configured key rectangles, omitting SPACE when requested. */
    public List<KeystrokesLayout.KeyBox> boxes(int originX, int originY, int keySize, int gap) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        List<KeystrokesLayout.KeyBox> layout = KeystrokesLayout.boxes(originX, originY, keySize, gap);
        if (showSpace.asBool()) {
            return layout;
        }
        List<KeystrokesLayout.KeyBox> filtered = new ArrayList<KeystrokesLayout.KeyBox>(layout.size());
        for (KeystrokesLayout.KeyBox box : layout) {
            if (!"SPACE".equals(box.label)) {
                filtered.add(box);
            }
        }
        return Collections.unmodifiableList(filtered);
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether CPS display is enabled. */
    public boolean showCps() {
        return showCps.asBool();
    }
}
