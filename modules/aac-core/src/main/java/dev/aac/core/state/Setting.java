package dev.aac.core.state;

import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * One configurable value belonging to a module. Metadata (id, kind, defaults, bounds) is immutable
 * while the current value is mutable through typed setters.
 */
public final class Setting {
    /** The kind of value a setting holds. */
    public enum Kind { BOOL, NUMBER, MODE, KEY, COLOR, TEXT }

    private final String id;
    private final Kind kind;
    private final boolean defaultBool;
    private final double defaultNumber;
    private final double min;
    private final double max;
    private final double step;
    private final int defaultMode;
    private final int defaultKey;
    private final int defaultColor;
    private final String defaultText;
    private final String[] modes;

    private boolean bool;
    private double number;
    private int modeIndex;
    private int key;
    private int color;
    private String text;
    private BooleanSupplier visibility;

    private Setting(String id, Kind kind, boolean defaultBool, double defaultNumber, double min,
                    double max, double step, int defaultMode, String[] modes, int defaultKey,
                    int defaultColor, String defaultText) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Setting id must not be empty");
        }
        this.id = id;
        this.kind = kind;
        this.defaultBool = defaultBool;
        this.defaultNumber = defaultNumber;
        this.min = min;
        this.max = max;
        this.step = step;
        this.defaultMode = defaultMode;
        this.modes = modes;
        this.defaultKey = defaultKey;
        this.defaultColor = defaultColor;
        this.defaultText = defaultText;
        reset();
    }

    /** Creates a boolean setting. */
    public static Setting bool(String id, boolean def) {
        return new Setting(id, Kind.BOOL, def, 0, 0, 0, 0, 0, new String[0], -1, 0, "");
    }

    /** Creates a numeric setting clamped to [min, max] and snapped to step. */
    public static Setting number(String id, double def, double min, double max, double step) {
        if (min > max) {
            throw new IllegalArgumentException("min must be <= max for setting " + id);
        }
        double st = step > 0 ? step : 0;
        double d = snap(def, min, max, st);
        return new Setting(id, Kind.NUMBER, false, d, min, max, st, 0, new String[0], -1, 0, "");
    }

    /** Creates a mode setting selecting one of the given names. */
    public static Setting mode(String id, int defIndex, String... modeNames) {
        String[] names = modeNames == null ? new String[0] : modeNames.clone();
        int def = names.length == 0 ? 0 : clampInt(defIndex, 0, names.length - 1);
        return new Setting(id, Kind.MODE, false, 0, 0, 0, 0, def, names, -1, 0, "");
    }

    /** Creates a keybind setting holding an LWJGL key code (-1 means none). */
    public static Setting key(String id, int defKey) {
        return new Setting(id, Kind.KEY, false, 0, 0, 0, 0, 0, new String[0],
                defKey < -1 ? -1 : defKey, 0, "");
    }

    /** Creates an ARGB color setting. */
    public static Setting color(String id, int defArgb) {
        return new Setting(id, Kind.COLOR, false, 0, 0, 0, 0, 0, new String[0], -1, defArgb, "");
    }

    /** Creates a text setting. */
    public static Setting text(String id, String defText) {
        return new Setting(id, Kind.TEXT, false, 0, 0, 0, 0, 0, new String[0], -1, 0,
                defText == null ? "" : defText);
    }

    /** Attaches a visibility condition evaluated by {@link #isVisible()}. */
    public Setting visibleWhen(BooleanSupplier cond) {
        this.visibility = cond;
        return this;
    }

    /** Returns true when no visibility condition is set or the condition evaluates to true. */
    public boolean isVisible() {
        return visibility == null || visibility.getAsBoolean();
    }

    /** Returns the translation key for this setting's label. */
    public String labelKey() {
        return "setting." + id;
    }

    public String id() { return id; }

    public Kind kind() { return kind; }

    public double min() { return min; }

    public double max() { return max; }

    public double step() { return step; }

    /** Returns a copy of the mode names (empty for non-mode settings). */
    public String[] modes() { return modes.clone(); }

    public boolean asBool() { return bool; }

    public void setBool(boolean value) { this.bool = value; }

    public double asNumber() { return number; }

    /** Sets the number, snapping to step and clamping to [min, max]. */
    public void setNumber(double value) { this.number = snap(value, min, max, step); }

    /** Returns the number rounded to the nearest int. */
    public int asInt() { return (int) Math.round(number); }

    public int asMode() { return modeIndex; }

    /** Selects a mode by index, clamped to the valid range. */
    public void setMode(int index) {
        modeIndex = modes.length == 0 ? 0 : clampInt(index, 0, modes.length - 1);
    }

    /** Selects a mode by name; unknown names are ignored. */
    public void setMode(String modeName) {
        if (modeName == null) {
            return;
        }
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(modeName)) {
                modeIndex = i;
                return;
            }
        }
    }

    /** Returns the current mode name, or an empty string when there are no modes. */
    public String asModeName() {
        return modes.length == 0 ? "" : modes[modeIndex];
    }

    public int asKey() { return key; }

    public void setKey(int value) { this.key = value < -1 ? -1 : value; }

    public int asColor() { return color; }

    public void setColor(int argb) { this.color = argb; }

    public String asText() { return text; }

    public void setText(String value) { this.text = value == null ? "" : value; }

    /** Restores this setting to its default value. */
    public void reset() {
        bool = defaultBool;
        number = defaultNumber;
        modeIndex = defaultMode;
        key = defaultKey;
        color = defaultColor;
        text = defaultText;
    }

    /** Copies the setting and its mode names while sharing the visibility condition. */
    public Setting copy() {
        Setting s = new Setting(id, kind, defaultBool, defaultNumber, min, max, step, defaultMode,
                modes.clone(), defaultKey, defaultColor, defaultText);
        s.bool = bool;
        s.number = number;
        s.modeIndex = modeIndex;
        s.key = key;
        s.color = color;
        s.text = text;
        s.visibility = visibility;
        return s;
    }

    /** Writes the current value under this setting's id into {@code out}. */
    public void writeTo(Map<String, Object> out) {
        switch (kind) {
            case BOOL: out.put(id, Boolean.valueOf(bool)); break;
            case NUMBER: out.put(id, Double.valueOf(number)); break;
            case MODE: out.put(id, asModeName()); break;
            case KEY: out.put(id, Integer.valueOf(key)); break;
            case COLOR: out.put(id, Integer.valueOf(color)); break;
            default: out.put(id, text); break;
        }
    }

    /** Reads the value from {@code in}, tolerating missing keys and wrong value types. */
    public void readFrom(Map<String, Object> in) {
        if (in == null) {
            return;
        }
        Object v = in.get(id);
        if (v == null) {
            return;
        }
        switch (kind) {
            case BOOL:
                if (v instanceof Boolean) {
                    setBool(((Boolean) v).booleanValue());
                }
                break;
            case NUMBER:
                if (v instanceof Number) {
                    setNumber(((Number) v).doubleValue());
                }
                break;
            case MODE:
                if (v instanceof String) {
                    setMode((String) v);
                } else if (v instanceof Number) {
                    setMode(((Number) v).intValue());
                }
                break;
            case KEY:
                if (v instanceof Number) {
                    setKey(((Number) v).intValue());
                }
                break;
            case COLOR:
                if (v instanceof Number) {
                    setColor(((Number) v).intValue());
                }
                break;
            default:
                if (v instanceof String) {
                    setText((String) v);
                }
                break;
        }
    }

    private static double snap(double value, double min, double max, double step) {
        double v = Double.isNaN(value) ? min : value;
        if (v < min) {
            v = min;
        }
        if (v > max) {
            v = max;
        }
        if (step > 0) {
            double snapped = min + Math.round((v - min) / step) * step;
            if (snapped < min) {
                snapped = min;
            }
            if (snapped > max) {
                snapped = max;
            }
            double inv = 1.0 / step;
            if (inv <= 1e9) {
                snapped = Math.round(snapped * inv) / inv;
            }
            v = snapped;
        }
        return v == 0.0 ? 0.0 : v;
    }

    private static int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    public String toString() {
        return "Setting{" + id + " " + kind + "}";
    }
}
