package dev.aac.game.ui;

import java.util.HashMap;
import java.util.Map;

/** Cache only truncated labels, including the exact font and available width. */
final class TextFit {
    private final Map<String, Entry> clipped = new HashMap<String, Entry>();
    private ClickGuiView.Host host;
    private float scale;
    private int count;

    private static final class Entry {
        float width, size;
        boolean bold, tail;
        String text;
        Entry next;
    }

    void begin(ClickGuiView.Host g, float factor) {
        if (g != host || scale != factor || count > 1024) {
            clipped.clear();
            count = 0;
            host = g;
            scale = factor;
        }
    }

    String fit(String s, float width, float size, boolean bold, boolean tail) {
        if (s == null || width <= 0) return "";
        if (host.measureText(s, size, bold) <= width) return s;
        Entry head = clipped.get(s);
        for (Entry e = head; e != null; e = e.next) {
            if (e.width == width && e.size == size && e.bold == bold && e.tail == tail) return e.text;
        }
        Entry entry = new Entry();
        entry.width = width;
        entry.size = size;
        entry.bold = bold;
        entry.tail = tail;
        entry.next = head;
        entry.text = truncate(s, width, size, bold, tail);
        clipped.put(s, entry);
        count++;
        return entry.text;
    }

    private String truncate(String s, float width, float size, boolean bold, boolean tail) {
        String best = "...";
        if (host.measureText(best, size, bold) > width) return "";
        int i = tail ? s.length() : 0;
        while (tail ? i > 0 : i < s.length()) {
            i = s.offsetByCodePoints(i, tail ? -1 : 1);
            String candidate = tail ? "..." + s.substring(i) : s.substring(0, i) + "...";
            if (host.measureText(candidate, size, bold) > width) break;
            best = candidate;
        }
        return best;
    }
}
