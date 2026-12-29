package dev.aac.core.i18n;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class I18n {
    private static final I18n INSTANCE = new I18n();

    private final Map<Language, Map<String, String>> translations;
    private final CopyOnWriteArrayList<Consumer<Language>> listeners =
            new CopyOnWriteArrayList<Consumer<Language>>();
    private volatile Language language = Language.EN_US;

    private I18n() {
        EnumMap<Language, Map<String, String>> loaded = new EnumMap<Language, Map<String, String>>(Language.class);
        for (Language value : Language.values()) loaded.put(value, load(value));
        translations = Collections.unmodifiableMap(loaded);
    }

    public static I18n get() {
        return INSTANCE;
    }

    public Language language() {
        return language;
    }

    public void setLanguage(Language language) {
        if (language == null) return;
        this.language = language;
        for (Consumer<Language> listener : listeners) {
            try {
                listener.accept(language);
            } catch (Throwable ignored) {
                // A listener must not prevent other listeners from being notified.
            }
        }
    }

    public void cycle() {
        setLanguage(language.next());
    }

    public String tr(String key, Object... args) {
        return tr(language, key, args);
    }

    public String tr(Language language, String key, Object... args) {
        if (key == null) return null;
        Language selected = language == null ? Language.EN_US : language;
        String value = translations.get(selected).get(key);
        if (value == null) value = translations.get(Language.EN_US).get(key);
        if (value == null) value = key;
        if (args == null) return value;
        for (int i = 0; i < args.length; i++) {
            value = value.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return value;
    }

    public boolean has(String key) {
        return key != null && translations.get(language).containsKey(key);
    }

    public int keyCount(Language language) {
        Language selected = language == null ? Language.EN_US : language;
        return translations.get(selected).size();
    }

    Map<String, String> entries(Language language) {
        Language selected = language == null ? Language.EN_US : language;
        return translations.get(selected);
    }

    public void addListener(Consumer<Language> listener) {
        if (listener != null) listeners.add(listener);
    }

    private static Map<String, String> load(Language language) {
        String path = "/assets/aac/lang/" + language.id() + ".json";
        try (InputStream stream = dev.aac.api.Resources.open(I18n.class, path)) {
            if (stream == null) throw new IllegalStateException("Missing language resource: " + path);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) bytes.write(buffer, 0, count);
            String json = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
            return Collections.unmodifiableMap(new LinkedHashMap<String, String>(MiniJson.parse(json)));
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load language resource: " + path, exception);
        }
    }
}
