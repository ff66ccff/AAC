package dev.aac.core.state;

import dev.aac.api.Environment;
import dev.aac.core.i18n.Language;
import dev.aac.core.modules.*;
import org.junit.jupiter.api.Test;

import static dev.aac.core.state.SettingAvailability.*;
import static org.junit.jupiter.api.Assertions.*;

class SettingAvailabilityTest {
    @Test
    void coversAllBuiltinsAndKeepsUnknownControlsReadOnly() {
        for (AacModule module : Modules.createAll()) {
            for (Setting setting : module.settings()) {
                assertNotEquals(UNKNOWN, module.settingAvailability(setting, Environment.VANILLA, true),
                        module.id() + "." + setting.id());
            }
        }
        assertEquals(UNKNOWN, new ClockModule().settingAvailability(
                Setting.bool("unknown", true), Environment.VANILLA, true));
        MisplaceModule orphan = new MisplaceModule();
        assertEquals(UNKNOWN, orphan.settingAvailability(orphan.setting("mode"), Environment.VANILLA, false));
    }

    @Test
    void distinguishesCapabilitiesAndDoesNotEraseSavedSettings() {
        AacModule totem = new AutoTotemModule();
        Setting health = totem.setting("health");
        health.setNumber(11);
        assertEquals(NO_OFFHAND, totem.settingAvailability(health, Environment.VANILLA, false));
        assertEquals(AVAILABLE, totem.settingAvailability(health, Environment.VANILLA, true));
        assertEquals(NO_READER, totem.settingAvailability(totem.setting("swap_back"), Environment.VANILLA, true));
        assertEquals(11, health.asInt());
        AacModule cape = new CapeModule();
        assertEquals(NO_ELYTRA, cape.settingAvailability(cape.setting("show_elytra"), Environment.FORGE, false));
        assertEquals(LOCAL_ONLY, cape.settingAvailability(cape.setting("show_others"), Environment.VANILLA, false));
        assertEquals(NO_READER, cape.settingAvailability(cape.setting("sway"), Environment.VANILLA, false));
        assertEquals(AVAILABLE, cape.settingAvailability(cape.setting("color"), Environment.CHEATBREAKER, false));
        AacModule tool = new AutoToolModule();
        assertEquals(UNSUPPORTED_CLIENT, tool.settingAvailability(tool.setting("prefer_efficiency"),
                Environment.CHEATBREAKER, false));
        assertEquals(AVAILABLE, tool.settingAvailability(tool.setting("prefer_efficiency"), Environment.LUNAR, false));
    }

    @Test
    void everyUnconsumedSettingIsReadOnlyOnBothBridges() throws Exception {
        java.util.Properties properties = new java.util.Properties();
        try (java.io.InputStream in = getClass().getResourceAsStream("/assets/aac/setting-readers.properties")) {
            properties.load(in);
        }
        int count = 0;
        for (AacModule module : Modules.createAll()) {
            String[] keys = properties.getProperty(module.id()).split(" ");
            assertEquals(module.settings().size(), keys.length, module.id());
            for (String key : keys) {
                if (!key.startsWith("-")) continue;
                Setting setting = module.setting(key.substring(1));
                assertNotNull(setting);
                assertNotEquals(AVAILABLE, module.settingAvailability(setting, Environment.VANILLA, true));
                assertNotEquals(AVAILABLE, module.settingAvailability(setting, Environment.CHEATBREAKER, false));
                count++;
            }
        }
        assertTrue(count > 0);
    }

    @Test
    void disabledReasonsAreLocalized() {
        for (SettingAvailability reason : values()) {
            if (reason == AVAILABLE) continue;
            assertFalse(reason.label(Language.EN_US).isEmpty());
            assertNotEquals(reason.label(Language.EN_US), reason.label(Language.ZH_CN));
        }
    }
}
