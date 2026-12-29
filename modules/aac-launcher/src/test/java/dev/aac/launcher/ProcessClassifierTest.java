package dev.aac.launcher;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcessClassifierTest {
    @Test
    void recognizesCommonMinecraftLaunchers() {
        assertTrue(ProcessClassifier.isLikelyMinecraft(
                "java", "java -cp game.jar net.minecraft.client.main.Main"));
        assertTrue(ProcessClassifier.isLikelyMinecraft(
                "java", "java cp forge.jar net.minecraft.launchwrapper.Launch"));
        assertTrue(ProcessClassifier.isLikelyMinecraft("Lunar Client", "java lunar genesis"));
        assertTrue(ProcessClassifier.isLikelyMinecraft("CheatBreaker Start", "java"));
        assertTrue(ProcessClassifier.isLikelyMinecraft("java", "java fabric knot"));
    }

    @Test
    void rejectsUnrelatedJavaProcesses() {
        assertFalse(ProcessClassifier.isLikelyMinecraft("java -jar foo.jar", "java -jar foo.jar"));
        assertFalse(ProcessClassifier.isLikelyMinecraft("Gradle Daemon", "gradle daemon"));
        assertFalse(ProcessClassifier.isLikelyMinecraft(null, null));
    }
}
