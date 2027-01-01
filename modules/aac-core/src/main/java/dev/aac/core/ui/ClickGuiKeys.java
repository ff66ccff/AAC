package dev.aac.core.ui;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.KeyNames;
import java.util.List;

/** Existing profile integers retain the low 12 bits for LWJGL keys or 1000 + button. */
public final class ClickGuiKeys {
    public static final int CTRL = 4096, SHIFT = 8192, ALT = 16384;

    private ClickGuiKeys() {}

    public static int modifier(int key) {
        switch (key) {
            case 29: case 157: return CTRL;
            case 42: case 54: return SHIFT;
            case 56: case 184: return ALT;
            default: return 0;
        }
    }

    public static int base(int code) { return code & 4095; }
    public static int modifiers(int code) { return code & (CTRL | SHIFT | ALT); }

    public static boolean valid(int code) {
        int key = base(code);
        return code > 0 && code < 32768 && ((key > 1 && key < 256) || (key >= 1002 && key <= 1007));
    }

    public static String display(int code) {
        if (!valid(code)) return KeyNames.name(code);
        int key = base(code);
        return ((code & CTRL) != 0 ? "Ctrl+" : "") + ((code & ALT) != 0 ? "Alt+" : "")
                + ((code & SHIFT) != 0 ? "Shift+" : "")
                + (key >= 1003 ? "M" + (key - 999) : KeyNames.name(key));
    }

    public static boolean conflict(AacModule module, List<AacModule> all, int menuKey) {
        int key = module.keybind();
        if (key <= 0) return false;
        if (base(key) == menuKey) return true;
        for (int i = 0; i < all.size(); i++) {
            AacModule other = all.get(i);
            if (other != module && key == other.keybind()) return true;
        }
        return false;
    }
}
