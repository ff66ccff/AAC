package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tracks potion effects and builds plain HUD lines. */
public final class PotionStatusModel {
    private final Map<String, Effect> effects = new HashMap<String, Effect>();

    /** A potion effect with its remaining duration in game ticks. */
    public static final class Effect {
        public final String name;
        public final int amplifier;
        public final int durationTicks;
        public final boolean ambient;

        public Effect(String name, int amplifier, int durationTicks, boolean ambient) {
            this.name = name;
            this.amplifier = amplifier;
            this.durationTicks = durationTicks;
            this.ambient = ambient;
        }
    }

    /** Stores or replaces an effect with the same name. */
    public void set(Effect effect) {
        if (effect != null && effect.name != null) {
            effects.put(effect.name, effect);
        }
    }

    /** Advances finite effects and removes those that expire. */
    public void tick(int ticks) {
        if (ticks <= 0) {
            return;
        }
        List<String> expired = new ArrayList<String>();
        for (Map.Entry<String, Effect> entry : effects.entrySet()) {
            Effect effect = entry.getValue();
            if (effect.durationTicks > 0) {
                long remaining = (long) effect.durationTicks - ticks;
                if (remaining <= 0L) {
                    expired.add(entry.getKey());
                } else {
                    entry.setValue(new Effect(effect.name, effect.amplifier,
                            (int) remaining, effect.ambient));
                }
            }
        }
        for (String name : expired) {
            effects.remove(name);
        }
    }

    /** Removes all tracked effects. */
    public void clear() {
        effects.clear();
    }

    /** Builds effect lines in alphabetical name order. */
    public List<String> lines(boolean showDuration) {
        List<Effect> ordered = new ArrayList<Effect>(effects.values());
        Collections.sort(ordered, new Comparator<Effect>() {
            @Override
            public int compare(Effect first, Effect second) {
                return first.name.compareTo(second.name);
            }
        });
        List<String> result = new ArrayList<String>();
        for (Effect effect : ordered) {
            StringBuilder line = new StringBuilder(effect.name);
            if (effect.amplifier >= 0) {
                line.append(' ').append(amplifierName(effect.amplifier + 1));
            }
            if (showDuration) {
                line.append(' ').append(formatDuration(effect.durationTicks));
            }
            if (effect.ambient) {
                line.append(" (ambient)");
            }
            result.add(line.toString());
        }
        return result;
    }

    /** Returns the number of tracked effects. */
    public int count() {
        return effects.size();
    }

    private static String amplifierName(int level) {
        if (level > 10) {
            return Integer.toString(level);
        }
        String[] roman = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return roman[Math.max(1, level) - 1];
    }

    private static String formatDuration(int ticks) {
        if (ticks <= 0) {
            return "**:**";
        }
        int totalSeconds = ticks / 20;
        return String.format(java.util.Locale.ROOT, "%d:%02d", Integer.valueOf(totalSeconds / 60),
                Integer.valueOf(totalSeconds % 60));
    }
}
