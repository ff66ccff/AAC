package dev.aac.core.modules;

import dev.aac.core.hud.KeystrokesLayout;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Configures and provides geometry for the keystrokes HUD. */
public final class KeystrokesModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "KEY", "CPS"));
    private final Setting showCps = add(Setting.bool("show_cps", true));
    private final Setting showSpace = add(Setting.bool("show_space", true));
    private final Setting showMouse = add(Setting.bool("show_mouse", true));
    private final Setting outline = add(Setting.bool("outline", true));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting animation = add(Setting.bool("animation", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting keySize = add(Setting.number("key_size", 16, 12, 32, 1));
    private final Setting color = add(Setting.color("color", 0xFF7C8CFF));
    private final Setting anchor = add(Setting.mode("anchor", 5, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "keystrokes";
    }

    /** Returns the configured key rectangles, omitting hidden keys. */
    public List<KeystrokesLayout.KeyBox> boxes(int originX, int originY, int keySize, int gap) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        return previewBoxes(originX, originY, keySize, gap);
    }

    public boolean cpsOnly() { return "CPS".equals(mode.asModeName()); }

    public List<KeystrokesLayout.KeyBox> previewBoxes(int originX, int originY, int keySize, int gap) {
        List<KeystrokesLayout.KeyBox> layout = KeystrokesLayout.boxes(originX, originY, keySize, gap);
        boolean hideSpace = !showSpace.asBool();
        boolean hideMouse = !showMouse.asBool();
        if (!hideSpace && !hideMouse) {
            return layout;
        }
        List<KeystrokesLayout.KeyBox> filtered = new ArrayList<KeystrokesLayout.KeyBox>(layout.size());
        for (KeystrokesLayout.KeyBox box : layout) {
            if (hideSpace && "SPACE".equals(box.label)) {
                continue;
            }
            if (hideMouse && ("LMB".equals(box.label) || "RMB".equals(box.label))) {
                continue;
            }
            if (hideSpace && ("LMB".equals(box.label) || "RMB".equals(box.label))) {
                box = new KeystrokesLayout.KeyBox(box.label, box.x, box.y - keySize - gap, box.width, box.height);
            }
            filtered.add(box);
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

    public boolean showMouse() {
        return showMouse.asBool();
    }

    public boolean outline() {
        return outline.asBool();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public boolean animation() {
        return animation.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public int keySize() {
        return keySize.asInt();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int offsetX() {
        return offsetX.asInt();
    }

    public int offsetY() {
        return offsetY.asInt();
    }
}
