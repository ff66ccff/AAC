package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the data needed to display enabled module names in a text HUD. */
public final class TextGuiModel {
    private boolean showCategory;
    private boolean showCount;
    private boolean reverse;
    private String sortMode = "DEFAULT";
    private boolean lowercase;

    /** Creates a text HUD model with the requested display options. */
    public TextGuiModel(boolean showCategory, boolean showCount, boolean reverse) {
        this.showCategory = showCategory;
        this.showCount = showCount;
        this.reverse = reverse;
    }

    public void setShowCategory(boolean value) {
        showCategory = value;
    }

    public void setShowCount(boolean value) {
        showCount = value;
    }

    public void setReverse(boolean value) {
        reverse = value;
    }

    /** Selects DEFAULT, ALPHABETICAL or LENGTH ordering. */
    public void setSortMode(String value) {
        sortMode = value == null ? "DEFAULT" : value;
    }

    public String sortMode() {
        return sortMode;
    }

    /** Controls whether entry names are rendered in lowercase. */
    public void setLowercase(boolean value) {
        lowercase = value;
    }

    public boolean lowercase() {
        return lowercase;
    }

    /** Returns entries grouped by first category appearance while preserving group order. */
    public List<Entry> entries(List<ModuleView> enabledModules) {
        List<Entry> result = new ArrayList<Entry>();
        if (enabledModules == null || enabledModules.isEmpty()) {
            return result;
        }

        Map<String, List<ModuleView>> groups = new LinkedHashMap<String, List<ModuleView>>();
        for (ModuleView module : enabledModules) {
            if (module == null) {
                continue;
            }
            List<ModuleView> group = groups.get(module.category);
            if (group == null) {
                group = new ArrayList<ModuleView>();
                groups.put(module.category, group);
            }
            group.add(module);
        }

        for (List<ModuleView> group : groups.values()) {
            for (ModuleView module : group) {
                String entryName = module.name;
                if (showCategory) {
                    entryName = "[" + module.category + "] " + entryName;
                }
                if (lowercase && entryName != null) {
                    entryName = entryName.toLowerCase(Locale.ROOT);
                }
                result.add(new Entry(entryName, module.category, module.colorArgb));
            }
        }

        if ("ALPHABETICAL".equals(sortMode)) {
            Collections.sort(result, new Comparator<Entry>() {
                @Override
                public int compare(Entry first, Entry second) {
                    String a = first.name == null ? "" : first.name;
                    String b = second.name == null ? "" : second.name;
                    return String.CASE_INSENSITIVE_ORDER.compare(a, b);
                }
            });
        } else if ("LENGTH".equals(sortMode)) {
            Collections.sort(result, new Comparator<Entry>() {
                @Override
                public int compare(Entry first, Entry second) {
                    int a = first.name == null ? 0 : first.name.length();
                    int b = second.name == null ? 0 : second.name.length();
                    if (a != b) {
                        return Integer.compare(b, a);
                    }
                    return String.CASE_INSENSITIVE_ORDER.compare(
                            first.name == null ? "" : first.name,
                            second.name == null ? "" : second.name);
                }
            });
        }

        if (reverse) {
            Collections.reverse(result);
        }
        return result;
    }

    /** Returns the number of entries in a list. */
    public int count(List<Entry> entries) {
        return entries == null ? 0 : entries.size();
    }

    /** Returns the widest line including horizontal padding. */
    public int width(List<Entry> entries, TextMeasurer measurer, int pad) {
        if (entries == null || entries.isEmpty()) {
            return 0;
        }
        if (measurer == null) {
            throw new IllegalArgumentException("Text measurer must not be null");
        }

        int widest = 0;
        for (Entry entry : entries) {
            int lineWidth = measurer.width(entry == null ? "" : entry.name);
            if (lineWidth > widest) {
                widest = lineWidth;
            }
        }
        return widest + 2 * pad;
    }

    /** A module value used as input to the HUD model. */
    public static final class ModuleView {
        public final String id;
        public final String name;
        public final String category;
        public final int colorArgb;

        public ModuleView(String id, String name, String category, int colorArgb) {
            this.id = id;
            this.name = name == null ? id : name;
            this.category = category;
            this.colorArgb = colorArgb;
        }
    }

    /** One rendered text line and its color/category metadata. */
    public static final class Entry {
        public final String name;
        public final String category;
        public final int colorArgb;

        public Entry(String name, String category, int colorArgb) {
            this.name = name;
            this.category = category;
            this.colorArgb = colorArgb;
        }
    }

    /** Measures text without depending on a rendering implementation. */
    public interface TextMeasurer {
        int width(String text);
    }
}
