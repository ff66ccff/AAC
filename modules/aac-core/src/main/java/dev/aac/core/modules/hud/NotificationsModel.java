package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Keeps up to eight HUD notifications in insertion order. */
public final class NotificationsModel {
    private static final int MAX_TOASTS = 8;

    /** An immutable notification with its original display duration. */
    public static final class Toast {
        public final String text;
        public final long createdAtNanos;
        public final long durationNanos;

        public Toast(String text, long createdAtNanos, long durationNanos) {
            this.text = text;
            this.createdAtNanos = createdAtNanos;
            this.durationNanos = durationNanos;
        }
    }

    private final List<Toast> toasts = new ArrayList<Toast>(MAX_TOASTS);
    private long durationNanos = TimeUnit.MILLISECONDS.toNanos(2500L);

    /** Sets the duration for future notifications, clamped to 200 through 30000 ms. */
    public void setDurationMillis(long ms) {
        durationNanos = TimeUnit.MILLISECONDS.toNanos(Math.max(200L, Math.min(ms, 30000L)));
    }

    /** Adds a nonblank notification, dropping the oldest if the list is full. */
    public void push(String text, long nanoTime) {
        removeExpired(nanoTime);
        if (text == null || text.chars().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))) {
            return;
        }
        if (toasts.size() == MAX_TOASTS) {
            toasts.remove(0);
        }
        toasts.add(new Toast(text, nanoTime, durationNanos));
    }

    /** Removes expired notifications and returns an immutable snapshot, oldest first. */
    public List<Toast> active(long nanoTime) {
        removeExpired(nanoTime);
        return Collections.unmodifiableList(new ArrayList<Toast>(toasts));
    }

    /** Returns the active count at the time most recently supplied to push or active. */
    public int size() {
        return toasts.size();
    }

    /** Removes all notifications. */
    public void clear() {
        toasts.clear();
    }

    private void removeExpired(long nanoTime) {
        toasts.removeIf(toast -> nanoTime - toast.createdAtNanos >= toast.durationNanos);
    }
}
