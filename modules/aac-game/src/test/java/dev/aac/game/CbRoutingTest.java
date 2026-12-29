package dev.aac.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CbRoutingTest extends BridgeTestFixture {

    @Test
    void cheatBreakerClassRoutesToCbBridge() throws Exception {
        Object minecraft = Class.forName("IlIIIlIlIllIllIllIIllIlIl")
                .getDeclaredConstructor()
                .newInstance();

        CoreBridge.install(minecraft);

        assertNotNull(CoreBridge.adapter());
        assertEquals("dev.aac.game.CbBridge", CoreBridge.adapter().getClass().getName());
    }
}
