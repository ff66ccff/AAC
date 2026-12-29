package dev.aac.core.i18n;

import java.util.Locale;

public enum Language {
    EN_US("en_us"),
    ZH_CN("zh_cn");

    private final String id;

    Language(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Language byId(String id) {
        if (id == null) return EN_US;
        String normalized = id.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        for (Language language : values()) {
            if (language.id.equals(normalized)) return language;
        }
        return EN_US;
    }

    public Language next() {
        Language[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
