package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure screen-space geometry helpers for ESP overlays. */
public final class EspRender {
    private static final float HEALTH_BAR_WIDTH = 2.0F;

    private EspRender() {
    }

    /** An immutable screen-space line segment. */
    public static final class Line {
        public final float x1;
        public final float y1;
        public final float x2;
        public final float y2;

        public Line(float x1, float y1, float x2, float y2) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
        }
    }

    /** Returns the top, right, bottom and left edges of a valid rectangle. */
    public static List<Line> boxLines(EspModel.ScreenRect r) {
        if (!isValid(r)) {
            return Collections.emptyList();
        }
        List<Line> lines = new ArrayList<Line>(4);
        lines.add(new Line(r.x, r.y, r.right(), r.y));
        lines.add(new Line(r.right(), r.y, r.right(), r.bottom()));
        lines.add(new Line(r.right(), r.bottom(), r.x, r.bottom()));
        lines.add(new Line(r.x, r.bottom(), r.x, r.y));
        return lines;
    }

    /** Returns a line from the bottom-center of the screen to the rectangle center. */
    public static Line tracer(float screenW, float screenH, EspModel.ScreenRect r) {
        if (!isValid(r)) {
            return null;
        }
        return new Line(screenW / 2.0F, screenH, r.centerX(), r.centerY());
    }

    /** Returns a left-side health bar as {x, y, width, height}. */
    public static float[] healthBar(EspModel.ScreenRect r, double health, double maxHealth,
            float offset) {
        if (!isValid(r) || maxHealth <= 0.0D) {
            return null;
        }
        double fraction = health / maxHealth;
        if (fraction < 0.0D) {
            fraction = 0.0D;
        } else if (fraction > 1.0D) {
            fraction = 1.0D;
        }
        float height = (float) (r.height * fraction);
        float y = r.y + r.height * (1.0F - (float) fraction);
        return new float[] {r.x - offset, y, HEALTH_BAR_WIDTH, height};
    }

    private static boolean isValid(EspModel.ScreenRect r) {
        return r != null && r.valid && r.width > 0.0F && r.height > 0.0F;
    }
}
