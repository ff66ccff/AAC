package dev.aac.core.state;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/** Stores and formats a small combination of keys. */
public final class KeyChordModel {
    public static final int MAX_KEYS = 4;

    private final List<Integer> keys = new ArrayList<Integer>();

    /** Adds a positive key code unless it is already present or the chord is full. */
    public void addKey(int keyCode) {
        if (keyCode <= 0 || keys.contains(Integer.valueOf(keyCode)) || keys.size() >= MAX_KEYS) {
            return;
        }
        keys.add(Integer.valueOf(keyCode));
    }

    /** Removes the given key code if present. */
    public void removeKey(int keyCode) {
        keys.remove(Integer.valueOf(keyCode));
    }

    /** Removes every key from this chord. */
    public void clear() {
        keys.clear();
    }

    /** Returns the key codes in insertion order as an immutable snapshot. */
    public List<Integer> keys() {
        return Collections.unmodifiableList(new ArrayList<Integer>(keys));
    }

    /** Returns true when every key in this non-empty chord is down. */
    public boolean isPressed(IntPredicate keyDown) {
        if (keys.isEmpty() || keyDown == null) {
            return false;
        }
        for (Integer key : keys) {
            if (!keyDown.test(key.intValue())) {
                return false;
            }
        }
        return true;
    }

    /** Returns true when currentKeys contains exactly this chord, ignoring order and duplicates. */
    public boolean matches(int[] currentKeys) {
        if (keys.isEmpty() || currentKeys == null || currentKeys.length == 0) {
            return false;
        }
        List<Integer> unique = new ArrayList<Integer>();
        for (int key : currentKeys) {
            Integer value = Integer.valueOf(key);
            if (!unique.contains(value)) {
                unique.add(value);
            }
        }
        return keys.size() == unique.size() && unique.containsAll(keys);
    }

    /** Formats this chord in insertion order, joining key names with plus signs. */
    public String label(IntFunction<String> keyName) {
        return join(keys, keyName);
    }

    /** Formats positive key codes in ascending order, removing duplicates. */
    public static String format(int[] keyCodes, IntFunction<String> keyName) {
        if (keyCodes == null || keyCodes.length == 0) {
            return "";
        }
        List<Integer> sorted = new ArrayList<Integer>();
        for (int key : keyCodes) {
            if (key > 0) {
                Integer value = Integer.valueOf(key);
                if (!sorted.contains(value)) {
                    sorted.add(value);
                }
            }
        }
        Collections.sort(sorted);
        return join(sorted, keyName);
    }

    private static String join(List<Integer> keyCodes, IntFunction<String> keyName) {
        StringBuilder result = new StringBuilder();
        for (Integer key : keyCodes) {
            if (result.length() > 0) {
                result.append('+');
            }
            String name = keyName == null ? null : keyName.apply(key.intValue());
            result.append(name == null ? "KEY_" + key : name);
        }
        return result.toString();
    }
}
