package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Builds HUD lines for coordinates, facing direction and frame rate. */
public final class CoordsFpsModel {
    private boolean showCoords = true;
    private boolean showFps = true;
    private boolean showDirection = true;
    private boolean showPing;
    private boolean showLabels = true;
    private String coordsFormat = "DECIMAL";

    public void setShowCoords(boolean value) {
        showCoords = value;
    }

    public void setShowFps(boolean value) {
        showFps = value;
    }

    public void setShowDirection(boolean value) {
        showDirection = value;
    }

    public void setShowPing(boolean value) {
        showPing = value;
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

    public boolean showPing() {
        return showPing;
    }

    /** Selects DECIMAL or INTEGER coordinate formatting. */
    public void setCoordsFormat(String value) {
        coordsFormat = value == null ? "DECIMAL" : value;
    }

    public String coordsFormat() {
        return coordsFormat;
    }

    /** Controls whether labels such as XYZ and FPS are included. */
    public void setShowLabels(boolean value) {
        showLabels = value;
    }

    public boolean showLabels() {
        return showLabels;
    }

    /** Returns an immutable snapshot of the visible lines in display order. */
    public List<String> lines(double x, double y, double z, float yaw, int fps) {
        return lines(x, y, z, yaw, fps, -1);
    }

    /** Returns lines including an optional ping value when showPing is enabled. */
    public List<String> lines(double x, double y, double z, float yaw, int fps, int ping) {
        List<String> lines = new ArrayList<String>(3);
        if (showCoords) {
            String coords = "INTEGER".equals(coordsFormat)
                    ? HudFormats.formatCoordsInteger(x, y, z)
                    : HudFormats.formatCoords(x, y, z);
            if (!showLabels) {
                int colon = coords.indexOf(": ");
                if (colon >= 0) {
                    coords = coords.substring(colon + 2);
                }
            }
            if (showDirection) {
                coords += " " + HudFormats.direction(yaw);
            }
            lines.add(coords);
        } else if (showDirection) {
            lines.add("Facing " + HudFormats.direction(yaw));
        }
        if (showFps) {
            lines.add(showLabels ? HudFormats.formatFps(fps) : Integer.toString(fps));
        }
        if (showPing && ping >= 0) {
            lines.add(showLabels ? "Ping: " + ping + "ms" : ping + "ms");
        }
        return Collections.unmodifiableList(lines);
    }
}
