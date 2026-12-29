package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tracks timed potion effects and builds plain HUD lines. */
public final class PotionTimingModel {
    private static final int MAX_EFFECTS = 16;
    private static final long TICK_MILLIS = 50L;

    private final Map<EffectKey, Effect> effects = new LinkedHashMap<EffectKey, Effect>();

    /** A potion effect with an absolute expiration time. */
    public static final class Effect {
        public final String name;
        public final int amplifier;
        public final long expiresAtMillis;

        public Effect(String name, int amplifier, long expiresAtMillis) {
            this.name = name;
            this.amplifier = amplifier;
            this.expiresAtMillis = expiresAtMillis;
        }
    }

    /** Adds an effect, extending an existing matching effect to the later expiration. */
    public void add(String name, int amplifier, long nowMillis, int durationTicks) {
        if (name == null || name.isEmpty()) {
            return;
        }
        EffectKey key = new EffectKey(name, amplifier);
        if (durationTicks <= 0) {
            effects.remove(key);
            return;
        }

        long durationMillis = (long) durationTicks * TICK_MILLIS;
        long expiresAt = nowMillis > Long.MAX_VALUE - durationMillis
                ? Long.MAX_VALUE : nowMillis + durationMillis;
        Effect current = effects.get(key);
        if (current != null && current.expiresAtMillis > expiresAt) {
            expiresAt = current.expiresAtMillis;
        }
        effects.put(key, new Effect(name, amplifier, expiresAt));
        while (effects.size() > MAX_EFFECTS) {
            removeFirst();
        }
    }

    /** Returns the ceiling of the remaining duration in ticks, or zero when absent or expired. */
    public int remainingTicks(String name, int amplifier, long nowMillis) {
        if (name == null || name.isEmpty()) {
            return 0;
        }
        Effect effect = effects.get(new EffectKey(name, amplifier));
        if (effect == null || nowMillis >= effect.expiresAtMillis) {
            if (effect != null) {
                effects.remove(new EffectKey(name, amplifier));
            }
            return 0;
        }
        long remainingMillis = effect.expiresAtMillis - nowMillis;
        long ticks = (remainingMillis + TICK_MILLIS - 1L) / TICK_MILLIS;
        return ticks > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) ticks;
    }

    /** Formats a duration as minutes and two-digit seconds. */
    public String formatDuration(long remainingMillis) {
        if (remainingMillis < 0L) {
            return "0:00";
        }
        long totalSeconds = remainingMillis / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        StringBuilder result = new StringBuilder();
        result.append(minutes).append(':');
        if (seconds < 10L) {
            result.append('0');
        }
        result.append(seconds);
        return result.toString();
    }

    /** Builds active effect lines in alphabetical name order. */
    public List<String> lines(long nowMillis, boolean showDuration) {
        removeExpired(nowMillis);
        List<Effect> ordered = new ArrayList<Effect>(effects.values());
        Collections.sort(ordered, new Comparator<Effect>() {
            @Override
            public int compare(Effect first, Effect second) {
                int byName = first.name.compareTo(second.name);
                return byName != 0 ? byName : Integer.compare(first.amplifier, second.amplifier);
            }
        });

        List<String> result = new ArrayList<String>();
        for (Effect effect : ordered) {
            StringBuilder line = new StringBuilder(effect.name);
            line.append(' ').append(effect.amplifier);
            if (showDuration) {
                line.append(' ').append(formatDuration(effect.expiresAtMillis - nowMillis));
            }
            result.add(line.toString());
        }
        return result;
    }

    /** Removes every effect with the given name. */
    public boolean remove(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        boolean removed = false;
        Iterator<Map.Entry<EffectKey, Effect>> iterator = effects.entrySet().iterator();
        while (iterator.hasNext()) {
            if (name.equals(iterator.next().getKey().name)) {
                iterator.remove();
                removed = true;
            }
        }
        return removed;
    }

    /** Removes all tracked effects. */
    public void clear() {
        effects.clear();
    }

    /** Returns the number of tracked effects. */
    public int size() {
        return effects.size();
    }

    private void removeExpired(long nowMillis) {
        Iterator<Map.Entry<EffectKey, Effect>> iterator = effects.entrySet().iterator();
        while (iterator.hasNext()) {
            if (nowMillis >= iterator.next().getValue().expiresAtMillis) {
                iterator.remove();
            }
        }
    }

    private void removeFirst() {
        Iterator<EffectKey> iterator = effects.keySet().iterator();
        if (iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private static final class EffectKey {
        private final String name;
        private final int amplifier;

        private EffectKey(String name, int amplifier) {
            this.name = name;
            this.amplifier = amplifier;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof EffectKey)) {
                return false;
            }
            EffectKey that = (EffectKey) other;
            return amplifier == that.amplifier && name.equals(that.name);
        }

        @Override
        public int hashCode() {
            return 31 * name.hashCode() + amplifier;
        }
    }
}
