package dev.aac.core.ui;

import dev.aac.core.state.Setting;
import java.awt.Color;
import java.math.BigDecimal;
import java.util.Locale;

/** Transactional numeric and color edits. No live setting changes before Apply. */
public final class ClickGuiEditor {
    public enum Popup { NONE, NUMBER, COLOR, THEME, FILTER }
    public enum Channel { SV, HUE, ALPHA, OPACITY, BLUR, VOLUME }
    private Setting target;
    private Popup popup = Popup.NONE;
    private String buffer = "";
    private boolean replace, invalid;
    private final float[] hsv = new float[3];
    private int argb;

    public Popup popup() { return popup; }
    public boolean active() { return popup != Popup.NONE; }
    public boolean invalid() { return invalid; }
    public String buffer() { return buffer; }
    public int argb() { return argb; }
    public float hue() { return hsv[0]; }
    public float saturation() { return hsv[1]; }
    public float brightness() { return hsv[2]; }

    public void open(Popup kind, Setting setting) {
        popup = kind;
        target = setting;
        replace = true;
        invalid = false;
        if (kind == Popup.COLOR) choose(setting.asColor());
        else if (kind == Popup.NUMBER) buffer = number(setting.asNumber());
        else buffer = "";
    }

    public void close() { open(Popup.NONE, null); }

    public void choose(int color) {
        argb = color;
        Color.RGBtoHSB(color >>> 16 & 255, color >>> 8 & 255, color & 255, hsv);
        buffer = hex(argb);
        replace = true;
        invalid = false;
    }

    public void adjust(Channel part, float x, float y, ClickGuiPreferences prefs) {
        x = Math.max(0, Math.min(1, x));
        y = Math.max(0, Math.min(1, y));
        int alpha = argb >>> 24;
        switch (part) {
            case OPACITY: prefs.setOpacity(70 + Math.round(30 * x)); return;
            case BLUR: prefs.setBlur(Math.round(3 * x)); return;
            case VOLUME: prefs.setVolume(Math.round(100 * x)); return;
            case SV: hsv[1] = x; hsv[2] = 1 - y; break;
            case HUE: hsv[0] = x; break;
            case ALPHA: alpha = Math.round(255 * x); break;
            default: return;
        }
        argb = alpha << 24 | (Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]) & 0xFFFFFF);
        buffer = hex(argb);
        invalid = false;
        replace = true;
    }

    public void type(String ch, boolean backspace) {
        if (popup != Popup.NUMBER && popup != Popup.COLOR) return;
        if (backspace) {
            buffer = buffer.isEmpty() ? "" : buffer.substring(0, buffer.length() - 1);
        } else if (ch != null && ch.length() == 1) {
            boolean color = popup == Popup.COLOR;
            if ((color ? "0123456789abcdefABCDEF#" : "0123456789.-+").indexOf(ch.charAt(0)) < 0) return;
            if (replace) buffer = "";
            if (buffer.length() < (color ? 9 : 24)) buffer += ch;
        } else return;
        replace = false;
        invalid = false;
        if (popup == Popup.COLOR && validHex()) {
            String typed = buffer;
            String raw = typed.startsWith("#") ? typed.substring(1) : typed;
            int rgb = (int) Long.parseLong(raw, 16);
            choose(raw.length() == 6 ? (argb & 0xFF000000) | rgb : rgb);
            buffer = typed;
            replace = false;
        }
    }

    private boolean validHex() {
        return buffer.matches("#?(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{8})");
    }

    public boolean apply(ClickGuiPreferences prefs) {
        if (popup == Popup.NUMBER) {
            try {
                double value = Double.parseDouble(buffer);
                if (!Double.isFinite(value)) throw new NumberFormatException();
                target.setNumber(value);
            } catch (NumberFormatException e) {
                invalid = replace = true;
                return false;
            }
        } else if (popup == Popup.COLOR) {
            if (!validHex()) {
                invalid = replace = true;
                return false;
            }
            target.setColor(argb);
            prefs.rememberColor(argb);
        }
        close();
        return true;
    }

    public static String hex(int value) { return String.format(Locale.ROOT, "#%08X", value); }
    public static String number(double value) {
        return Double.isFinite(value) ? BigDecimal.valueOf(value).stripTrailingZeros().toPlainString() : "-";
    }
}
