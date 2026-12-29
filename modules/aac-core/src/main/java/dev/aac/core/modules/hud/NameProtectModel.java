package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces the player's real name in text with a configured alias. */
public final class NameProtectModel {
    private String realName;
    private String alias;

    /** Sets the real name to protect. */
    public void setRealName(String realName) {
        this.realName = realName;
    }

    /** Sets the alias used in place of the real name. */
    public void setAlias(String alias) {
        this.alias = alias;
    }

    /** Replaces every case-insensitive occurrence of the real name in the given text. */
    public String protect(String text) {
        if (text == null || realName == null || realName.isEmpty() || alias == null) {
            return text;
        }
        Pattern pattern = Pattern.compile(Pattern.quote(realName),
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        Matcher matcher = pattern.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String matched = matcher.group();
            String replacement = alias;
            if (matched.equals(matched.toUpperCase(java.util.Locale.ROOT))) {
                replacement = alias.toUpperCase(java.util.Locale.ROOT);
            } else if (matched.equals(matched.toLowerCase(java.util.Locale.ROOT))) {
                replacement = alias.toLowerCase(java.util.Locale.ROOT);
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /** Returns a new list with each line protected independently. */
    public List<String> protectAll(List<String> lines) {
        List<String> protectedLines = new ArrayList<String>();
        if (lines == null) {
            return protectedLines;
        }
        for (String line : lines) {
            protectedLines.add(protect(line));
        }
        return protectedLines;
    }

    /** Returns the configured real name. */
    public String realName() {
        return realName;
    }

    /** Returns the configured alias. */
    public String alias() {
        return alias;
    }
}
