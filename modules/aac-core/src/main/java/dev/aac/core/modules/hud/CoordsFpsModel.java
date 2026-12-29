package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Builds HUD lines for coordinates, facing direction and frame rate. */
public final class CoordsFpsModel {
    private boolean showCoords = true;
    private boolean showFps = true;
    private boolean showDirection = true;

    public void setShowCoords(boolean value) {
        showCoords = value;
    }

    public void setShowFps(boolean value) {
        showFps = value;
    }

    public void setShowDirection(boolean value) {
        showDirection = value;
    }

    public boolean showCoords() {
        return showCoords;
    }

    public boolean showFps() {
        return showFps;
    }

    public boolean showDirection() {
        return showDirection;
    }

    /** Returns an immutable snapshot of the visible lines in display order. */
    public List<String> lines(double x, double y, double z, float yaw, int fps) {
        List<String> lines = new ArrayList<String>(2);
        if (showCoords) {
            String coords = HudFormats.formatCoords(x, y, z);
            if (showDirection) {
                coords += " " + HudFormats.direction(yaw);
            }
            lines.add(coords);
        } else if (showDirection) {
            lines.add("Facing " + HudFormats.direction(yaw));
        }
        if (showFps) {
            lines.add(HudFormats.formatFps(fps));
        }
        return Collections.unmodifiableList(lines);
    }
}
