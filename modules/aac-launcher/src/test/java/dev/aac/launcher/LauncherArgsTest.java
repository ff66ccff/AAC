package dev.aac.launcher;

import org.junit.jupiter.api.Test;

import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LauncherArgsTest {
    @Test
    void parsesSimpleCommands() {
        assertEquals(AacLauncher.Command.LIST, AacLauncher.parse(new String[]{"list"}).command());
        assertEquals(AacLauncher.Command.AUTO, AacLauncher.parse(new String[]{"auto"}).command());
        assertEquals(AacLauncher.Command.VERSION, AacLauncher.parse(new String[]{"version"}).command());
        assertEquals(AacLauncher.Command.HELP, AacLauncher.parse(new String[]{"help"}).command());
    }

    @Test
    void parsesAttachOptions() {
        AacLauncher.ParsedArgs parsed = AacLauncher.parse(new String[]{
                "attach", "1234", "--jar", "agent.jar", "--agent-args", "aac.agent"});

        assertEquals(AacLauncher.Command.ATTACH, parsed.command());
        assertEquals("1234", parsed.pid());
        assertEquals(Paths.get("agent.jar"), parsed.jar());
        assertEquals("aac.agent", parsed.agentArgs());
    }

    @Test
    void parsesAutoJarOption() {
        AacLauncher.ParsedArgs parsed = AacLauncher.parse(new String[]{"auto", "--jar", "agent.jar"});

        assertEquals(AacLauncher.Command.AUTO, parsed.command());
        assertEquals(Paths.get("agent.jar"), parsed.jar());
    }

    @Test
    void rejectsInvalidInput() {
        assertThrows(IllegalArgumentException.class, () -> AacLauncher.parse(new String[]{"unknown"}));
        assertThrows(IllegalArgumentException.class, () -> AacLauncher.parse(new String[]{"attach"}));
        assertThrows(IllegalArgumentException.class, () -> AacLauncher.parse(new String[]{"attach", "abc"}));
        assertThrows(IllegalArgumentException.class,
                () -> AacLauncher.parse(new String[]{"list", "--jar", "agent.jar"}));
        assertThrows(IllegalArgumentException.class,
                () -> AacLauncher.parse(new String[]{"attach", "1", "--agent-args"}));
    }
}
