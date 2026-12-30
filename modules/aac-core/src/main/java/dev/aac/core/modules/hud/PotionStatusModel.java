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
    private boolean showAmplifier = true;
    private boolean sortByDuration;
    private int maxEffects = 16;

    /** A potion effect with its remaining duration in game ticks. */
    public static final class Effect {
        public final String name;
        public final int amplifier;
        public final int durationTicks;
        public final boolean ambient;
        public final int color;

        public Effect(String name, int amplifier, int durationTicks, boolean ambient) {
            this(name, amplifier, durationTicks, ambient, 0);
        }

        public Effect(String name, int amplifier, int durationTicks, boolean ambient, int color) {
            this.name = name;
            this.amplifier = amplifier;
            this.durationTicks = durationTicks;
            this.ambient = ambient;
            this.color = color;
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
                            (int) remaining, effect.ambient, effect.color));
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

    /** Controls whether amplifier levels are included in effect lines. */
    public void setShowAmplifier(boolean value) {
        showAmplifier = value;
    }

    public boolean showAmplifier() {
        return showAmplifier;
    }

    /** Selects whether lines are ordered by remaining duration instead of name. */
    public void setSortByDuration(boolean value) {
        sortByDuration = value;
    }

    public boolean sortByDuration() {
        return sortByDuration;
    }

    /** Sets the maximum number of effect lines emitted, clamped to 1..64. */
    public void setMaxEffects(int value) {
        maxEffects = Math.max(1, Math.min(64, value));
    }

    public int maxEffects() {
        return maxEffects;
    }

    /** Builds effect lines in alphabetical name order. */
    public List<String> lines(boolean showDuration) {
        return lines(showDuration, true);
    }

    /** Builds effect lines, optionally omitting ambient effects. */
    public List<String> lines(boolean showDuration, boolean includeAmbient) {
        List<Effect> ordered = orderedEffects(includeAmbient);
        List<String> result = new ArrayList<String>();
        for (Effect effect : ordered) {
            StringBuilder line = new StringBuilder(effect.name);
            if (showAmplifier && effect.amplifier >= 0) {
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

    /** Returns one ARGB color per line produced by {@link #lines(boolean, boolean)}. */
    public List<Integer> lineColors(boolean showDuration, boolean includeAmbient) {
        List<Effect> ordered = orderedEffects(includeAmbient);
        List<Integer> colors = new ArrayList<Integer>(ordered.size());
        for (Effect effect : ordered) {
            int color = effect.color;
            if (color == 0) {
                color = colorForName(effect.name);
            }
            colors.add(color);
        }
        return colors;
    }

    private List<Effect> orderedEffects(boolean includeAmbient) {
        List<Effect> ordered = new ArrayList<Effect>(effects.values());
        Collections.sort(ordered, new Comparator<Effect>() {
            @Override
            public int compare(Effect first, Effect second) {
                if (sortByDuration) {
                    int byDuration = Integer.compare(first.durationTicks, second.durationTicks);
                    if (byDuration != 0) {
                        return byDuration;
                    }
                }
                return first.name.compareTo(second.name);
            }
        });
        List<Effect> result = new ArrayList<Effect>();
        for (Effect effect : ordered) {
            if (result.size() >= maxEffects) {
                break;
            }
            if (effect.ambient && !includeAmbient) {
                continue;
            }
            result.add(effect);
        }
        return result;
    }

    /** Returns an approximate vanilla liquid color for common potion display names. */
    public static int colorForName(String name) {
        if (name == null) return 0xFF9AA9FF;
        String value = name.toLowerCase(java.util.Locale.ROOT);
        if (value.contains("speed") || value.contains("swift")) return 0xFF7CAFC6;
        if (value.contains("slowness")) return 0xFF5A6C81;
        if (value.contains("haste")) return 0xFFD9C043;
        if (value.contains("mining")) return 0xFF4A4217;
        if (value.contains("strength")) return 0xFF932423;
        if (value.contains("instant health") || value.equals("health")) return 0xFFF82423;
        if (value.contains("instant damage")) return 0xFF430A09;
        if (value.contains("jump")) return 0xFF22FF4C;
        if (value.contains("nausea")) return 0xFF551D4A;
        if (value.contains("regeneration")) return 0xFFCD5CAB;
        if (value.contains("resistance")) return 0xFF99453A;
        if (value.contains("fire resistance")) return 0xFFE49A3A;
        if (value.contains("water breathing")) return 0xFF2E5299;
        if (value.contains("invisibility")) return 0xFF7F8392;
        if (value.contains("night vision")) return 0xFFC2FF66;
        if (value.contains("hunger")) return 0xFF587653;
        if (value.contains("weakness")) return 0xFF484D48;
        if (value.contains("poison")) return 0xFF4E9331;
        if (value.contains("wither")) return 0xFF352A27;
        if (value.contains("health boost")) return 0xFFF87D23;
        if (value.contains("absorption")) return 0xFF2552A5;
        if (value.contains("saturation")) return 0xFFF82423;
        return 0xFF9AA9FF;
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
