package dev.aac.game;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CbRoutingTest {

    @BeforeEach
    void resetCoreBridgeBeforeTest() throws Exception {
        resetCoreBridge();
    }

    @AfterEach
    void resetCoreBridgeAfterTest() throws Exception {
        resetCoreBridge();
    }

    @Test
    void cheatBreakerClassRoutesToCbBridge() throws Exception {
        Object minecraft = Class.forName("IlIIIlIlIllIllIllIIllIlIl")
                .getDeclaredConstructor()
                .newInstance();

        CoreBridge.install(minecraft);

        assertNotNull(CoreBridge.adapter());
        assertEquals("dev.aac.game.CbBridge", CoreBridge.adapter().getClass().getName());
    }

    private static void resetCoreBridge() throws Exception {
        CoreBridge.setAdapter(null);
        Field installed = CoreBridge.class.getDeclaredField("installed");
        installed.setAccessible(true);
        installed.setBoolean(null, false);
    }
}
