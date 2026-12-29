package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Stores the lines displayed by a scoreboard HUD. */
public final class ScoreboardModel {
    private static final int MAX_LINES = 15;

    private final List<String> lines = new ArrayList<String>();

    /** Replaces the current lines, keeping at most the first fifteen entries. */
    public void setLines(List<String> values) {
        lines.clear();
        if (values == null) {
            return;
        }
        int limit = Math.min(values.size(), MAX_LINES);
        for (int index = 0; index < limit; index++) {
            lines.add(values.get(index));
        }
    }

    /** Returns an immutable snapshot of the current lines. */
    public List<String> lines() {
        return Collections.unmodifiableList(new ArrayList<String>(lines));
    }

    /** Returns the number of stored lines. */
    public int size() {
        return lines.size();
    }

    /** Returns whether the model has no lines. */
    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Returns the line at the given index, or null when the index is out of range. */
    public String lineAt(int index) {
        if (index < 0 || index >= lines.size()) {
            return null;
        }
        return lines.get(index);
    }

    /** Returns the widest line, or zero when no lines or measurer are available. */
    public int width(TextGuiModel.TextMeasurer measurer) {
        if (measurer == null || lines.isEmpty()) {
            return 0;
        }
        int widest = 0;
        for (String line : lines) {
            int measured = measurer.width(line == null ? "" : line);
            if (measured > widest) {
                widest = measured;
            }
        }
        return widest;
    }

    /** Removes all stored lines. */
    public void clear() {
        lines.clear();
    }
}
