package dev.aac.core.command;

import dev.aac.core.i18n.Language;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltinCommandsTest {
    @Test
    void togglesModulesAndReportsState() {
        Fixture fixture = new Fixture();
        assertEquals("Usage: .toggle <module>", fixture.dispatch(".toggle"));
        assertEquals("Unknown module: nope", fixture.dispatch(".toggle nope"));
        assertEquals("toggled SpRiNt on", fixture.dispatch(".toggle SpRiNt"));
        assertTrue(fixture.sprint.isEnabled());
        assertEquals("toggled SPRINT off", fixture.dispatch(".toggle SPRINT"));
        assertFalse(fixture.sprint.isEnabled());
    }

    @Test
    void listsModulesInRegistrationOrderWithAliases() {
        Fixture fixture = new Fixture();
        fixture.first.setEnabled(true);
        String expected = "first(on), sprint(off), last(off)";
        assertEquals(expected, fixture.dispatch(".modules"));
        assertEquals(expected, fixture.dispatch(".list"));
    }

    @Test
    void handlesProfileListsAndSwitching() {
        Fixture fixture = new Fixture();
        fixture.profileNames = Arrays.asList("default", "pvp");
        assertEquals("Profiles: default, pvp", fixture.dispatch(".profile"));
        assertEquals("Profile: pvp", fixture.dispatch(".profile pvp"));
        assertEquals("Unknown profile: missing", fixture.dispatch(".p missing"));
        assertEquals(Arrays.asList("pvp", "missing"), fixture.switchedProfiles);
        fixture.profileNames = Collections.emptyList();
        assertEquals("Profiles: (none)", fixture.dispatch(".profile"));
    }

    @Test
    void handlesLanguageAndHelpAliases() {
        Fixture fixture = new Fixture();
        assertEquals("Language: en_us", fixture.dispatch(".lang"));
        assertEquals("Language: en_us", fixture.dispatch(".lang en_us"));
        assertEquals("Language: ZH_CN", fixture.dispatch(".lang ZH_CN"));
        assertEquals("Unsupported language: XX", fixture.dispatch(".language XX"));
        assertEquals(Arrays.asList("en_us", "zh_cn", "xx"), fixture.setLanguages);
        assertEquals("Commands: help, toggle, modules, profile, lang", fixture.dispatch(".help"));
        assertEquals("Commands: help, toggle, modules, profile, lang", fixture.dispatch(".h"));
        assertEquals("Commands: help, toggle, modules, profile, lang", fixture.dispatch(".?"));
        assertEquals("toggled sprint on", fixture.dispatch(".t sprint"));
    }

    @Test
    void parsesInvalidEmptyWhitespaceAndQuotedInputsAsImplemented() {
        assertTrue(CommandParser.parse(null).isEmpty());
        assertTrue(CommandParser.parse("   \t").isEmpty());
        assertTrue(CommandParser.parse(".   ").isEmpty());

        CommandParser.Parsed unprefixed = CommandParser.parse("toggle   Sprint");
        assertEquals("toggle", unprefixed.label);
        assertEquals(Arrays.asList("Sprint"), Arrays.asList(unprefixed.args));

        CommandParser.Parsed spaced = CommandParser.parse(".toggle   Sprint\tFast");
        assertEquals("toggle", spaced.label);
        assertEquals(Arrays.asList("Sprint", "Fast"), Arrays.asList(spaced.args));

        CommandParser.Parsed quoted = CommandParser.parse(".profile \"my profile\"");
        assertEquals("profile", quoted.label);
        assertEquals(Arrays.asList("\"my", "profile\""), Arrays.asList(quoted.args));
    }

    @Test
    void suggestsBuiltinCommandsFromTheirRegistry() {
        Fixture fixture = new Fixture();
        CommandSuggestionModel suggestions = new CommandSuggestionModel(fixture.registry);

        assertEquals(Collections.singletonList(".toggle"), suggestions.suggest(".to"));
        assertTrue(suggestions.suggest(".to").contains(".toggle"));
    }

    @Test
    void rejectsNullContextAndConvertsContextFailuresToFeedback() {
        assertThrows(IllegalArgumentException.class, () -> BuiltinCommands.create(null));
        final Fixture fixture = new Fixture();
        BuiltinCommands.Context broken = new BuiltinCommands.Context() {
            @Override
            public ModuleManager modules() {
                throw new IllegalStateException();
            }

            @Override
            public List<String> profiles() {
                throw new IllegalStateException();
            }

            @Override
            public boolean switchProfile(String name) {
                throw new IllegalStateException();
            }

            @Override
            public Language language() {
                throw new IllegalStateException();
            }

            @Override
            public boolean setLanguage(String languageId) {
                throw new IllegalStateException();
            }
        };
        CommandRegistry registry = BuiltinCommands.create(broken);
        assertEquals("Command failed: toggle", registry.dispatch(".toggle sprint", '.'));
        assertEquals("Command failed: modules", registry.dispatch(".modules", '.'));
        assertEquals("Command failed: profile", registry.dispatch(".profile", '.'));
        assertEquals("Command failed: profile", registry.dispatch(".profile pvp", '.'));
        assertEquals("Command failed: lang", registry.dispatch(".lang", '.'));
        assertEquals("Command failed: lang", registry.dispatch(".lang en_us", '.'));
        assertEquals("Commands: help, toggle, modules, profile, lang", registry.dispatch(".help", '.'));
        assertEquals(Collections.emptyList(), fixture.switchedProfiles);
    }

    private static final class Fixture implements BuiltinCommands.Context {
        private final ModuleManager manager = new ModuleManager();
        private final DummyModule first = new DummyModule("first");
        private final DummyModule sprint = new DummyModule("sprint");
        private final DummyModule last = new DummyModule("last");
        private List<String> profileNames = Collections.emptyList();
        private final List<String> switchedProfiles = new ArrayList<String>();
        private final List<String> setLanguages = new ArrayList<String>();
        private final CommandRegistry registry;

        private Fixture() {
            manager.register(first);
            manager.register(sprint);
            manager.register(last);
            registry = BuiltinCommands.create(this);
        }

        private String dispatch(String input) {
            return registry.dispatch(input, '.');
        }

        @Override
        public ModuleManager modules() {
            return manager;
        }

        @Override
        public List<String> profiles() {
            return profileNames;
        }

        @Override
        public boolean switchProfile(String name) {
            switchedProfiles.add(name);
            return "pvp".equals(name);
        }

        @Override
        public Language language() {
            return Language.EN_US;
        }

        @Override
        public boolean setLanguage(String languageId) {
            setLanguages.add(languageId);
            return "en_us".equals(languageId) || "zh_cn".equals(languageId);
        }
    }

    private static final class DummyModule extends AacModule {
        private final String id;

        private DummyModule(String id) {
            this.id = id;
        }

        @Override
        public Category category() {
            return Category.MOVEMENT;
        }

        @Override
        public String id() {
            return id;
        }
    }
}
