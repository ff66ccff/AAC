package dev.aac.core.ui;

import dev.aac.core.state.Json;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/** Global UI preferences. Profiles own the module settings themselves. */
public final class ClickGuiPreferences {
    private static final int[] ACCENTS = {0xFF67E8F9, 0xFF34D399, 0xFFA78BFA};
    private final List<String> favorites = new ArrayList<String>();
    private final List<String> recent = new ArrayList<String>();
    private final List<Integer> colors = new ArrayList<Integer>();
    private int accent, opacity = 95, blur, volume = 30;
    private boolean sound, motion = true;

    public int accent() { return ACCENTS[accent]; }
    public int opacity() { return opacity; }
    public int blur() { return blur; }
    public int volume() { return volume; }
    public boolean sound() { return sound; }
    public boolean motion() { return motion; }
    public void cycleAccent() { accent = (accent + 1) % ACCENTS.length; }
    public void setOpacity(int value) { opacity = clamp(value, 70, 100); }
    public void setBlur(int value) { blur = clamp(value, 0, 3); }
    public void setVolume(int value) { volume = clamp(value, 0, 100); }
    public void setSound(boolean on) { sound = on; }
    public void setMotion(boolean on) { motion = on; }
    public void resetTheme() { accent = blur = 0; opacity = 95; }

    public boolean favorite(String id) { return favorites.contains(id); }
    public void toggleFavorite(String id) {
        if (id != null && !favorites.remove(id)) favorites.add(id);
    }
    public boolean recent(String id) { return recent.contains(id); }
    public void visit(String id) {
        if (id != null) remember(recent, id, 12);
    }
    public int colorCount() { return colors.size(); }
    public int color(int i) { return colors.get(i); }
    public void rememberColor(int argb) { remember(colors, argb, 6); }

    private static <T> void remember(List<T> list, T item, int max) {
        list.remove(item);
        list.add(0, item);
        if (list.size() > max) list.remove(max);
    }

    Map<String, Object> save() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        out.put("accent", accent);
        out.put("opacity", opacity);
        out.put("blur", blur);
        out.put("motion", motion);
        out.put("sound", sound);
        out.put("volume", volume);
        out.put("favorites", new ArrayList<String>(favorites));
        out.put("recent", new ArrayList<String>(recent));
        out.put("colors", new ArrayList<Integer>(colors));
        return out;
    }

    void load(Object raw) {
        if (!(raw instanceof Map)) return;
        Map<String, Object> in = Json.asObject(raw);
        accent = clamp(Json.asInt(in.get("accent"), 0), 0, ACCENTS.length - 1);
        setOpacity(Json.asInt(in.get("opacity"), 95));
        setBlur(Json.asInt(in.get("blur"), 0));
        setVolume(Json.asInt(in.get("volume"), 30));
        sound = Json.asBool(in.get("sound"), false);
        motion = Json.asBool(in.get("motion"), true);
        ids(favorites, in.get("favorites"), 512);
        ids(recent, in.get("recent"), 12);
        colors.clear();
        if (in.get("colors") instanceof List) {
            for (Object item : (List<?>) in.get("colors")) {
                if (item instanceof Number) {
                    int rgb = ((Number) item).intValue();
                    if (!colors.contains(rgb)) colors.add(rgb);
                    if (colors.size() == 6) break;
                }
            }
        }
    }

    private static void ids(List<String> dest, Object raw, int limit) {
        dest.clear();
        if (!(raw instanceof List)) return;
        for (Object item : (List<?>) raw) {
            if (item instanceof String && !dest.contains(item)) dest.add((String) item);
            if (dest.size() == limit) break;
        }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
