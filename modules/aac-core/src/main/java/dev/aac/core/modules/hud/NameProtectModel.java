package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces the player's real name in text with a configured alias. */
public final class NameProtectModel {
    private String realName;
    private String alias;
    private String prefix = "";
    private String suffix = "";
    private boolean caseSensitive;
    private boolean replaceSelf = true;

    /** Sets the real name to protect. */
    public void setRealName(String realName) {
        this.realName = realName;
    }

    /** Sets the alias used in place of the real name. */
    public void setAlias(String alias) {
        this.alias = alias;
    }

    /** Sets text placed before the replacement alias. */
    public void setPrefix(String value) {
        prefix = value == null ? "" : value;
    }

    /** Sets text placed after the replacement alias. */
    public void setSuffix(String value) {
        suffix = value == null ? "" : value;
    }

    public String prefix() {
        return prefix;
    }

    public String suffix() {
        return suffix;
    }

    /** Selects case-sensitive or case-insensitive name matching. */
    public void setCaseSensitive(boolean value) {
        caseSensitive = value;
    }

    public boolean caseSensitive() {
        return caseSensitive;
    }

    /** Controls whether the configured real name is replaced at all. */
    public void setReplaceSelf(boolean value) {
        replaceSelf = value;
    }

    public boolean replaceSelf() {
        return replaceSelf;
    }

    /** Replaces every occurrence of the real name in the given text. */
    public String protect(String text) {
        if (text == null || realName == null || realName.isEmpty() || alias == null
                || !replaceSelf) {
            return text;
        }
        int flags = caseSensitive ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        Pattern pattern = Pattern.compile(Pattern.quote(realName), flags);
        Matcher matcher = pattern.matcher(text);
        String replacement = prefix + alias + suffix;
        return matcher.replaceAll(Matcher.quoteReplacement(replacement));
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
