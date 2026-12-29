package dev.aac.core.hud;

import dev.aac.core.modules.hud.HudFormats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Builds the visible lines for the client watermark. */
public final class WatermarkModel {
    private boolean showName = true;
    private boolean showFps = true;
    private boolean showPing = true;
    private boolean showTime = true;

    public void setShowName(boolean value) {
        showName = value;
    }

    public void setShowFps(boolean value) {
        showFps = value;
    }

    public void setShowPing(boolean value) {
        showPing = value;
    }

    public void setShowTime(boolean value) {
        showTime = value;
    }

    /** Returns an immutable snapshot of the enabled watermark lines. */
    public List<String> lines(String clientName, int fps, int ping, long epochMillis,
            String timeZoneId) {
        List<String> lines = new ArrayList<String>(4);
        if (showName) {
            lines.add(clientName == null || clientName.trim().isEmpty() ? "AAC" : clientName);
        }
        if (showFps) {
            lines.add("FPS " + fps);
        }
        if (showPing) {
            lines.add("Ping " + ping + "ms");
        }
        if (showTime) {
            lines.add(HudFormats.formatClock(epochMillis, timeZoneId));
        }
        return Collections.unmodifiableList(lines);
    }
}
