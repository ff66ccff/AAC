package dev.aac.core.ui;

import dev.aac.core.modules.hud.HudLayout.Box;

/** Provides pure position snapping helpers for HUD elements. */
public final class HudSnapModel {
    public static final int THRESHOLD = 6;

    private HudSnapModel() {
    }

    /** Snaps a value to a target when it is within the given threshold. */
    public static int snap(int value, int target, int threshold) {
        int distance = threshold < 0 ? 0 : threshold;
        if (Math.abs((long) value - (long) target) <= distance) {
            return target;
        }
        return value;
    }

    /** Returns the horizontally snapped coordinate in a single-element array. */
    public static int[] snapX(int x, int width, int screenWidth, int threshold) {
        int clamped = clamp(x, screenWidth - width);
        int right = screenWidth - width;
        int center = screenWidth / 2 - width / 2;
        return new int[] { snapTargets(clamped, threshold, screenWidth - width, 0, right, center) };
    }

    /** Returns the vertically snapped coordinate in a single-element array. */
    public static int[] snapY(int y, int height, int screenHeight, int threshold) {
        int clamped = clamp(y, screenHeight - height);
        int bottom = screenHeight - height;
        int center = screenHeight / 2 - height / 2;
        return new int[] { snapTargets(clamped, threshold, screenHeight - height, 0, bottom, center) };
    }

    /** Clamps and independently snaps a position, returning its x and y coordinates. */
    public static int[] position(int x, int y, int width, int height, int screenWidth,
                                 int screenHeight, int threshold) {
        int[] snappedX = snapX(x, width, screenWidth, threshold);
        int[] snappedY = snapY(y, height, screenHeight, threshold);
        return new int[] { snappedX[0], snappedY[0] };
    }

    /** One axis of a group drag. Screen anchors win, then the nearest peer, then the grid. */
    static int[] align(int origin, int size, int screen, int grid, Iterable<Box> peers,
                       boolean horizontal) {
        int limit = Math.max(0, screen - size);
        int center = screen / 2 - size / 2;
        int[] anchors = {0, limit, center};
        int[] guides = {0, screen, screen / 2};
        for (int i = 0; i < anchors.length; i++) {
            if (isValidTarget(anchors[i], limit) && Math.abs(origin - anchors[i]) <= THRESHOLD) {
                return new int[] {anchors[i], guides[i]};
            }
        }
        int best = 4;
        int result = clamp(Math.round(origin / (float) grid) * grid, limit);
        int guide = -1;
        for (Box peer : peers) {
            int start = horizontal ? peer.x : peer.y;
            int length = horizontal ? peer.width : peer.height;
            for (int target : new int[] {start, start + length / 2, start + length}) {
                for (int edge : new int[] {0, size / 2, size}) {
                    int candidate = target - edge;
                    int distance = Math.abs(candidate - origin);
                    if (distance < best && isValidTarget(candidate, limit)) {
                        best = distance;
                        result = candidate;
                        guide = target;
                    }
                }
            }
        }
        return new int[] {result, guide};
    }

    private static int clamp(int value, int max) {
        int upper = Math.max(0, max);
        return value < 0 ? 0 : (value > upper ? upper : value);
    }

    private static int snapTargets(int value, int threshold, int max, int first, int second,
                                   int third) {
        if (isValidTarget(first, max) && snap(value, first, threshold) == first) {
            return first;
        }
        if (isValidTarget(second, max) && snap(value, second, threshold) == second) {
            return second;
        }
        return isValidTarget(third, max) ? snap(value, third, threshold) : value;
    }

    private static boolean isValidTarget(int target, int max) {
        return target >= 0 && target <= Math.max(0, max);
    }
}
