package dev.aac.core.command;

import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Creates the built-in commands using an injectable application context. */
public final class BuiltinCommands {
    /** Supplies the state needed by built-in commands. */
    public interface Context {
        ModuleManager modules();

        List<String> profiles();

        boolean switchProfile(String name);

        Language language();

        boolean setLanguage(String languageId);
    }

    private BuiltinCommands() {
    }

    /** Creates a registry containing all built-in commands. */
    public static CommandRegistry create(final Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context must not be null");
        }
        CommandRegistry registry = new CommandRegistry();
        registry.register("toggle", new String[] {"t"}, args -> toggle(context, args));
        registry.register("modules", new String[] {"list"}, args -> modules(context));
        registry.register("profile", new String[] {"p"}, args -> profile(context, args));
        registry.register("lang", new String[] {"language"}, args -> language(context, args));
        registry.register("help", new String[] {"h", "?"},
                args -> "Commands: help, toggle, modules, profile, lang");
        return registry;
    }

    private static String toggle(Context context, String[] args) {
        try {
            if (args.length == 0) {
                return "Usage: .toggle <module>";
            }
            String id = args[0];
            AacModule module = context.modules().get(id.toLowerCase(Locale.ROOT));
            if (module == null) {
                return "Unknown module: " + id;
            }
            module.toggle();
            return "toggled " + id + " " + (module.isEnabled() ? "on" : "off");
        } catch (RuntimeException exception) {
            return "Command failed: toggle";
        }
    }

    private static String modules(Context context) {
        try {
            List<String> entries = new ArrayList<String>();
            for (AacModule module : context.modules().all()) {
                entries.add(module.id() + "(" + (module.isEnabled() ? "on" : "off") + ")");
            }
            return join(entries);
        } catch (RuntimeException exception) {
            return "Command failed: modules";
        }
    }

    private static String profile(Context context, String[] args) {
        try {
            if (args.length == 0) {
                List<String> profiles = context.profiles();
                return profiles.isEmpty() ? "Profiles: (none)"
                        : "Profiles: " + join(profiles);
            }
            String name = args[0];
            return context.switchProfile(name) ? "Profile: " + name
                    : "Unknown profile: " + name;
        } catch (RuntimeException exception) {
            return "Command failed: profile";
        }
    }

    private static String language(Context context, String[] args) {
        try {
            if (args.length == 0) {
                return "Language: " + context.language().id();
            }
            String requested = args[0];
            String id = requested.toLowerCase(Locale.ROOT);
            return context.setLanguage(id) ? "Language: " + requested
                    : "Unsupported language: " + requested;
        } catch (RuntimeException exception) {
            return "Command failed: lang";
        }
    }

    private static String join(List<String> values) {
        StringBuilder result = new StringBuilder();
        for (String value : values) {
            if (result.length() > 0) {
                result.append(", ");
            }
            result.append(value);
        }
        return result.toString();
    }
}
