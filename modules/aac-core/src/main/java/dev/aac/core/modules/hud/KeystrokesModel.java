package dev.aac.core.modules.hud;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

/** Tracks key states and recent mouse click rates without depending on game classes. */
public final class KeystrokesModel {
    private static final long WINDOW_NANOS = 1000000000L;

    /** Keys displayed by the keystrokes HUD. */
    public enum Key { W, A, S, D, SPACE, LMB, RMB }

    private final Map<Key, Boolean> down = new EnumMap<Key, Boolean>(Key.class);
    private final Map<Key, ArrayDeque<Long>> clicks = new EnumMap<Key, ArrayDeque<Long>>(Key.class);

    public KeystrokesModel() {
        for (Key key : Key.values()) {
            down.put(key, Boolean.FALSE);
            clicks.put(key, new ArrayDeque<Long>());
        }
    }

    public void press(Key key, boolean isDown, long nanoTime) {
        if (key == null) {
            return;
        }
        down.put(key, Boolean.valueOf(isDown));
    }

    public void click(Key key, long nanoTime) {
        if (key == null || !isMouse(key)) {
            return;
        }
        down.put(key, Boolean.TRUE);
        ArrayDeque<Long> times = clicks.get(key);
        times.addLast(Long.valueOf(nanoTime));
        removeExpired(times, nanoTime);
    }

    public void release(Key key) {
        if (key != null) {
            down.put(key, Boolean.FALSE);
        }
    }

    public boolean isDown(Key key) {
        return key != null && Boolean.TRUE.equals(down.get(key));
    }

    public double cps(Key key, long nanoTime) {
        if (key == null || !isMouse(key)) {
            return 0.0D;
        }
        ArrayDeque<Long> times = clicks.get(key);
        removeExpired(times, nanoTime);
        return (double) times.size();
    }

    public void reset() {
        for (Key key : Key.values()) {
            down.put(key, Boolean.FALSE);
            clicks.get(key).clear();
        }
    }

    private static boolean isMouse(Key key) {
        return key == Key.LMB || key == Key.RMB;
    }

    private static void removeExpired(ArrayDeque<Long> times, long now) {
        while (!times.isEmpty() && now - times.peekFirst().longValue() > WINDOW_NANOS) {
            times.removeFirst();
        }
    }
}
