package dev.aac.game;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void cheatBreaker2026_12_3ClassRoutesToCbBridge() throws Exception {
        Object minecraft = Class.forName("IllllIIIIIlIllllIIIlIlIll")
                .getDeclaredConstructor()
                .newInstance();

        CoreBridge.install(minecraft);

        assertNotNull(CoreBridge.adapter());
        assertEquals("dev.aac.game.CbBridge", CoreBridge.adapter().getClass().getName());
    }

    @Test
    void cbnNamesSelectTablePerBuild() {
        assertEquals(CbNames.MC_2026_12_3, CbNames.forMinecraftClass(CbNames.MC_2026_12_3).mcClass);
        assertEquals(CbNames.MC_2026_11_0, CbNames.forMinecraftClass(CbNames.MC_2026_11_0).mcClass);
        assertEquals(CbNames.MC_2026_11_0, CbNames.forMinecraftClass("something.else").mcClass);
        assertTrue(CbNames.isCheatBreakerClass(CbNames.MC_2026_11_0));
        assertTrue(CbNames.isCheatBreakerClass(CbNames.MC_2026_12_3));
        assertFalse(CbNames.isCheatBreakerClass("net.minecraft.client.Minecraft"));
    }
}
