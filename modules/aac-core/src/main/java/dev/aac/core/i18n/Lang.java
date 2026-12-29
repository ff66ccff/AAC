package dev.aac.core.i18n;

public final class Lang {
    private Lang() {
    }

    public static String tr(String key) {
        return I18n.get().tr(key);
    }

    public static String trf(String key, Object... args) {
        return I18n.get().tr(key, args);
    }
}
