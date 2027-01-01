package dev.aac.core.ui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Access-ordered cache for one font, style, scale and suffix. Each text keeps
 * its width and at most one truncated result, for the last restrictive limit.
 * Confine an instance to one render thread (even reads change LRU order).
 * Clear it when the underlying metrics change, e.g. after a font reload.
 */
public final class TextLayoutCache {
    @FunctionalInterface
    public interface Measurer {
        /** Return a deterministic, finite, non-negative width in layout units. */
        float width(String text);
    }

    private static final class Layout {
        final float width;
        float limit;
        String shortened;

        Layout(float width) {
            this.width = width;
        }
    }

    private final Measurer measurer;
    private final String suffix;
    private final Map<String, Layout> entries;

    public TextLayoutCache(int capacity, Measurer measurer, String suffix) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.measurer = Objects.requireNonNull(measurer, "measurer");
        this.suffix = Objects.requireNonNull(suffix, "suffix");
        entries = new LinkedHashMap<String, Layout>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Layout> eldest) {
                return size() > capacity;
            }
        };
    }

    public int size() {
        return entries.size();
    }

    public void clear() {
        entries.clear();
    }

    public float width(String text) {
        return entry(text).width;
    }

    /**
     * Returns the original text if it fits, otherwise the longest proper
     * code-point prefix plus the suffix, or "" if the suffix cannot fit.
     * Requires nondecreasing widths as the prefix before the suffix grows.
     * Does not interpret formatting codes or preserve grapheme clusters.
     */
    public String truncate(String text, float maxWidth) {
        checkWidth(maxWidth);
        Layout entry = entry(text);
        if (entry.width <= maxWidth) {
            return text;
        }
        if (entry.shortened == null || entry.limit != maxWidth) {
            entry.shortened = shorten(text, maxWidth);
            entry.limit = maxWidth;
        }
        return entry.shortened;
    }

    private String shorten(String text, float maxWidth) {
        if (measure(suffix) > maxWidth) {
            return "";
        }
        String best = suffix;
        int low = 0;
        int high = text.codePointCount(0, text.length());
        while (high - low > 1) {
            int mid = low + (high - low) / 2;
            int end = text.offsetByCodePoints(0, mid);
            String candidate = text.substring(0, end).concat(suffix);
            if (measure(candidate) <= maxWidth) {
                best = candidate;
                low = mid;
            } else {
                high = mid;
            }
        }
        return best;
    }

    private Layout entry(String text) {
        Objects.requireNonNull(text, "text");
        Layout entry = entries.get(text);
        if (entry == null) {
            entry = new Layout(measure(text));
            entries.put(text, entry);
        }
        return entry;
    }

    private float measure(String text) {
        float width = measurer.width(text);
        checkWidth(width);
        return width;
    }

    private static void checkWidth(float width) {
        if (!Float.isFinite(width) || width < 0) {
            throw new IllegalArgumentException("width must be finite and non-negative");
        }
    }
}
