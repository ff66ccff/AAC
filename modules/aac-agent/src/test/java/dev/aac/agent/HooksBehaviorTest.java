package dev.aac.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Isolated
class HooksBehaviorTest {

    @Test
    void attachWrapsOnHookObjectsAndDetachRemovesTheGlobalRuntime() {
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        RecordingRuntime runtime = new RecordingRuntime();
        Object payload = new Object();
        try {
            Hooks.attach(runtime);
            assertTrue(Hooks.attached());
            Hooks.clientTick(payload);
            assertEquals(Hooks.CLIENT_TICK, runtime.name);
            assertSame(payload, runtime.argument);

            Hooks.detach();
            assertFalse(Hooks.attached());
            Hooks.clientTick(new Object());
            assertSame(payload, runtime.argument);
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.RUNTIME_KEY);
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void loggingKeepsOnlyTheNewest4096Entries() throws Exception {
        Field logField = Hooks.class.getDeclaredField("LOG");
        Field loggingField = Hooks.class.getDeclaredField("logging");
        logField.setAccessible(true);
        loggingField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> log = (List<String>) logField.get(null);
        List<String> previousLog = Hooks.logSnapshot();
        boolean previousLogging = loggingField.getBoolean(null);
        try {
            log.clear();
            Hooks.setLogging(true);
            for (int i = 0; i < 4096; i++) Hooks.clientTick(null);
            Hooks.guiInput(null);

            List<String> snapshot = Hooks.logSnapshot();
            assertEquals(4096, snapshot.size());
            assertEquals(4095, snapshot.stream().filter("clientTick:null"::equals).count());
            assertEquals("guiInput:null", snapshot.get(snapshot.size() - 1));
        } finally {
            Hooks.setLogging(previousLogging);
            log.clear();
            log.addAll(previousLog);
        }
    }

    public static final class RecordingRuntime {
        String name;
        Object argument;

        public void onHook(String name, Object argument) {
            this.name = name;
            this.argument = argument;
        }
    }
}
