package dev.aac.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AacPathsTest {
    private final String originalHome = System.getProperty(AacPaths.PROP_HOME);

    @AfterEach
    void restoreHomeProperty() {
        if (originalHome == null) {
            System.clearProperty(AacPaths.PROP_HOME);
        } else {
            System.setProperty(AacPaths.PROP_HOME, originalHome);
        }
    }

    @Test
    void usesTrimmedOverrideAndDerivedDirectories() {
        System.setProperty(AacPaths.PROP_HOME, "  C:\\aac-test-home  ");

        File home = AacPaths.home();
        assertEquals(new File("C:\\aac-test-home"), home);
        assertEquals(new File(home, "profiles"), AacPaths.profilesDir());
        assertEquals(new File(home, "logs"), AacPaths.logsDir());
    }

    @Test
    void blankOrMissingOverrideFallsBackToUserHome() {
        System.clearProperty(AacPaths.PROP_HOME);
        File expected = new File(System.getProperty("user.home", "."), ".aac");
        assertEquals(expected, AacPaths.home());

        System.setProperty(AacPaths.PROP_HOME, "  ");
        assertEquals(expected, AacPaths.home());
    }
}
