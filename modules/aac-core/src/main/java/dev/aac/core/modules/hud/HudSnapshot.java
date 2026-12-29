package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mutable values and formatted display lines for a HUD snapshot. */
public final class HudSnapshot {
    public double x;
    public double y;
    public double z;
    public float yaw;
    public float pitch;
    public int fps;
    public float health;
    public String targetName;
    public double targetHealth = -1;
    public List<String> enabledModules = new ArrayList<String>();
    public List<String> armorLines = new ArrayList<String>();
    public List<String> potionLines = new ArrayList<String>();

    public void setPosition(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String coordsLine() {
        return HudFormats.formatCoords(x, y, z);
    }

    public String directionLine() {
        return HudFormats.direction(yaw);
    }

    public String fpsLine() {
        return HudFormats.formatFps(fps);
    }

    /** Returns an immutable list of the requested lines in display order. */
    public List<String> toLines(boolean includeCoords, boolean includeFps) {
        List<String> lines = new ArrayList<String>(2);
        if (includeCoords) {
            lines.add(coordsLine() + " " + directionLine());
        }
        if (includeFps) {
            lines.add(fpsLine());
        }
        return Collections.unmodifiableList(lines);
    }
}
