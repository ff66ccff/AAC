package dev.aac.core.ui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Sparse editor overrides. An absent property follows the active profile. */
public final class HudStyle {
    public enum Key {
        SCALE(50, 250), FONT(6, 32), SHADOW(0, 1), BACKGROUND(0, 1), RADIUS(0, 16),
        RGB(0, 0xFFFFFF), OPACITY(0, 100), ALIGN(0, 2), LOCKED(0, 1), HIDDEN(0, 1);

        public final int min;
        public final int max;

        Key(int min, int max) {
            this.min = min;
            this.max = max;
        }

        public int clamp(int value) {
            return Math.max(min, Math.min(max, value));
        }
    }

    public static final HudStyle DEFAULT = new HudStyle(Collections.emptyMap());
    private final Map<String, Object> values;

    private HudStyle(Map<String, Object> values) {
        this.values = Collections.unmodifiableMap(values);
    }

    public static HudStyle defaults(int font, boolean bg, boolean shadow, int opacity, int alignment) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put(Key.FONT.name(), font);
        data.put(Key.BACKGROUND.name(), bg ? 1 : 0);
        data.put(Key.SHADOW.name(), shadow ? 1 : 0);
        data.put(Key.OPACITY.name(), opacity);
        data.put(Key.ALIGN.name(), alignment);
        return new HudStyle(data);
    }

    public int get(Key key, int fallback) {
        Integer value = (Integer) values.get(key.name());
        return value == null ? fallback : value;
    }

    public boolean flag(Key key, boolean fallback) {
        return get(key, fallback ? 1 : 0) != 0;
    }

    public boolean locked() { return flag(Key.LOCKED, false); }
    public boolean hidden() { return flag(Key.HIDDEN, false); }
    public int percent() { return get(Key.SCALE, 100); }

    /** Null removes just this override. */
    public HudStyle with(Key key, Integer value) {
        Map<String, Object> copy = new LinkedHashMap<>(values);
        if (value == null) copy.remove(key.name());
        else copy.put(key.name(), key.clamp(value));
        return copy.isEmpty() ? DEFAULT : new HudStyle(copy);
    }

    Map<String, Object> values() { return values; }

    static HudStyle parse(Map<?, ?> data) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : data.entrySet()) {
            Key key = Key.valueOf(String.valueOf(entry.getKey()));
            int value = integer(entry.getValue());
            if (key.clamp(value) != value) throw new IllegalArgumentException("Invalid HUD style");
            values.put(key.name(), value);
        }
        if (values.isEmpty()) throw new IllegalArgumentException("Empty HUD style");
        return new HudStyle(values);
    }

    static int integer(Object value) {
        if (value instanceof Number) {
            Number n = (Number) value;
            if (n.doubleValue() == n.intValue()) return n.intValue();
        }
        throw new IllegalArgumentException("Expected HUD integer");
    }
}
