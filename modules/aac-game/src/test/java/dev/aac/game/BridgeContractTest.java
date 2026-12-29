package dev.aac.game;

import dev.aac.api.Namespace;
import dev.aac.core.game.GameApi;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BridgeContractTest {

    @Test
    void cheatBreakerNameResolverContract() {
        NameResolver resolver = new NameResolver(NameResolver.Mode.CB, null);

        assertEquals(Namespace.CB, resolver.namespace());
        assertFalse(resolver.hasMembers());
        assertEquals("IlIIIlIlIllIllIllIIllIlIl",
                resolver.className("net/minecraft/client/Minecraft"));
    }

    @Test
    void namedNameResolverPassesMemberNamesThrough() {
        NameResolver resolver = new NameResolver(NameResolver.Mode.NAMED, null);

        assertEquals("thePlayer",
                resolver.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertEquals("clickMouse",
                resolver.methodName("net/minecraft/client/Minecraft", "clickMouse", "()V"));
    }

    @Test
    void espTargetStoresConstructorValues() {
        EspTarget target = new EspTarget(1.25, 2.5, 3.75, 0.6, 1.8,
                "target", 19.5, true, 4.25);

        assertEquals(1.25, target.x);
        assertEquals(2.5, target.y);
        assertEquals(3.75, target.z);
        assertEquals(0.6, target.width);
        assertEquals(1.8, target.height);
        assertEquals("target", target.name);
        assertEquals(19.5, target.health);
        assertTrue(target.player);
        assertEquals(4.25, target.distance);
    }

    @Test
    void bridgesExposeTheirDeclaredContracts() throws ClassNotFoundException {
        Class<?> cbBridge = loadWithoutInitialization("dev.aac.game.CbBridge");
        Class<?> vanillaBridge = loadWithoutInitialization("dev.aac.game.VanillaBridge");

        assertDirectInterfaces(cbBridge, CoreBridge.Adapter.class, HudSource.class);
        assertDirectInterfaces(vanillaBridge, CoreBridge.Adapter.class, GameApi.class, HudSource.class);
    }

    @Test
    void gameRuntimeIsBiConsumerWithAcceptMethod() throws Exception {
        Class<?> runtime = loadWithoutInitialization("dev.aac.game.GameRuntime");

        assertTrue(BiConsumer.class.isAssignableFrom(runtime));
        Method accept = runtime.getMethod("accept", String.class, Object.class);
        assertEquals(void.class, accept.getReturnType());
    }

    private static Class<?> loadWithoutInitialization(String name) throws ClassNotFoundException {
        return Class.forName(name, false, BridgeContractTest.class.getClassLoader());
    }

    private static void assertDirectInterfaces(Class<?> type, Class<?>... expected) {
        Set<Class<?>> actual = new HashSet<Class<?>>(Arrays.asList(type.getInterfaces()));
        Set<Class<?>> required = new HashSet<Class<?>>(Arrays.asList(expected));
        assertTrue(actual.containsAll(required));
    }
}
