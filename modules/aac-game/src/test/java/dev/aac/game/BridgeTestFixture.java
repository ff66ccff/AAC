package dev.aac.game;

import dev.aac.agent.Hooks;
import dev.aac.api.Environment;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Isolated;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Hook slots hold objects, so save their identities even when the value isn't a String. */
@Isolated
abstract class BridgeTestFixture {
    private final Map<String, Object> properties = new HashMap<>();
    private CoreBridge.Adapter adapter;
    private boolean installed;
    private final RootState state = RootState.get();
    private GameApi game;
    private Environment environment;
    private boolean running;
    private long ticks;
    private List<AacModule> originalModules;

    @BeforeEach
    final void isolateBridge() throws Exception {
        adapter = (CoreBridge.Adapter) CoreBridge.adapter();
        installed = CoreBridge.installed();
        for (String key : new String[]{Hooks.RUNTIME_KEY, Hooks.PACKET_SEND_KEY, Hooks.PACKET_RECEIVE_KEY,
                Hooks.PACKET_CANCEL_KEY, Hooks.CHAT_KEY, Hooks.BLOCK_CANCEL_KEY}) {
            properties.put(key, System.getProperties().remove(key));
        }
        CoreBridge.setAdapter(null);
        field(CoreBridge.class, "installed").setBoolean(null, false);

        game = state.game();
        environment = state.environment();
        running = state.running();
        ticks = state.ticks();
        state.setGameApi(null);
        // Real adapter installation must not load a local profile or start file logging.
        field(RootState.class, "running").setBoolean(state, true);
        originalModules = new ArrayList<>(state.modules().all());
        for (AacModule module : originalModules) state.modules().unregister(module.id());
    }

    @AfterEach
    final void restoreBridge() throws Exception {
        properties.forEach((key, value) -> {
            if (value == null) System.getProperties().remove(key);
            else System.getProperties().put(key, value);
        });
        CoreBridge.setAdapter(adapter);
        field(CoreBridge.class, "installed").setBoolean(null, installed);

        state.setGameApi(game);
        state.setEnvironment(environment);
        field(RootState.class, "running").setBoolean(state, running);
        field(RootState.class, "ticks").setLong(state, ticks);
        ModuleManager modules = state.modules();
        for (AacModule module : new ArrayList<>(modules.all())) modules.unregister(module.id());
        for (AacModule module : originalModules) modules.register(module);
    }

    static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    // GameRuntime.get() otherwise reuses FALLBACK, including its started flag and counters.
    static GameRuntime attachFreshRuntime() throws ReflectiveOperationException {
        Constructor<GameRuntime> constructor = GameRuntime.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        GameRuntime runtime = constructor.newInstance();
        Hooks.attach(runtime);
        return runtime;
    }
}
