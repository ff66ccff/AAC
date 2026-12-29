package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;

/** Builds the text lines shown above an entity name tag. */
public final class NameTagsModel {
    private NameTagsModel() {
    }

    /** Builds name, optional health, and optional distance lines. */
    public static List<String> tagLines(String name, double health, double maxHealth,
                                        double distance, boolean showHealth,
                                        boolean showDistance, double scale) {
        List<String> lines = new ArrayList<String>();
        String visibleName = name == null || name.trim().length() == 0 ? "Unknown" : name;
        lines.add(visibleName);
        if (showHealth) {
            lines.add("HP: " + HudFormats.formatHealth(health)
                    + "/" + HudFormats.formatHealth(maxHealth));
        }
        if (showDistance) {
            lines.add(HudFormats.formatDistance(distance));
        }
        return lines;
    }

    /** Immutable container for callers that prefer a named tag value. */
    public static final class Tag {
        public final String lines;

        public Tag(String lines) {
            this.lines = lines == null ? "" : lines;
        }
    }
}
