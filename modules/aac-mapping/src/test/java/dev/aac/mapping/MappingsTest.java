package dev.aac.mapping;

import dev.aac.api.McVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MappingsTest {

    @Test
    void parsesVersionStrings() {
        assertEquals(new McVersion(1, 8, 9), McVersion.parse("1.8.9"));
        assertEquals(new McVersion(1, 21, 5), McVersion.parse("1.21.5"));
        assertEquals(new McVersion(26, 2, 0), McVersion.parse("26.2"));
        assertEquals(new McVersion(1, 7, 10), McVersion.parse("1.7.10"));
        assertTrue(McVersion.parse("1.8.9").compareTo(McVersion.parse("1.12.2")) < 0);
        assertTrue(McVersion.parse("1.21.5").compareTo(McVersion.parse("26.2")) < 0);
        assertTrue(McVersion.parse("1.8.9").isLegacy());
        assertFalse(McVersion.parse("1.20.1").isLegacy());
    }

    @Test
    void resolvesSrg1889() {
        MappingTable srg = Mappings.forSrg("1.8.9");
        assertEquals("ave", srg.className("net/minecraft/client/Minecraft"));
        assertEquals("func_71407_l", srg.methodName("net/minecraft/client/Minecraft", "runTick", "()V"));
        assertEquals("func_147116_af", srg.methodName("net/minecraft/client/Minecraft", "clickMouse", "()V"));
        assertEquals("func_147121_ag", srg.methodName("net/minecraft/client/Minecraft", "rightClickMouse", "()V"));
        assertEquals("func_147108_a", srg.methodName("net/minecraft/client/Minecraft", "displayGuiScreen", "(Lnet/minecraft/client/gui/GuiScreen;)V"));
        assertEquals("field_71439_g", srg.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertEquals("field_71441_e", srg.fieldName("net/minecraft/client/Minecraft", "theWorld"));
        assertEquals("field_71476_x", srg.fieldName("net/minecraft/client/Minecraft", "objectMouseOver"));
    }

    @Test
    void resolvesObf1889() {
        MappingTable obf = Mappings.forObf("1.8.9");
        assertEquals("ave", obf.className("net/minecraft/client/Minecraft"));
        assertEquals("s", obf.methodName("net/minecraft/client/Minecraft", "runTick", "()V"));
        assertEquals("aw", obf.methodName("net/minecraft/client/Minecraft", "clickMouse", "()V"));
        assertEquals("ax", obf.methodName("net/minecraft/client/Minecraft", "rightClickMouse", "()V"));
        assertEquals("h", obf.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertEquals("f", obf.fieldName("net/minecraft/client/Minecraft", "theWorld"));
        assertEquals("s", obf.fieldName("net/minecraft/client/Minecraft", "objectMouseOver"));
        // inherited members: GuiScreen.drawScreen is declared on GuiScreen
        assertEquals("a", obf.methodName("net/minecraft/client/gui/GuiScreen", "drawScreen", "(IIF)V"));
        assertEquals("k", obf.methodName("net/minecraft/client/gui/GuiScreen", "handleMouseInput", "()V"));
    }

    @Test
    void resolvesCbClassNames() {
        MappingTable cb = Mappings.forCheatBreaker("1.8.9");
        assertEquals("IlIIIlIlIllIllIllIIllIlIl", cb.className("net/minecraft/client/Minecraft"));
        assertEquals("IllllIIIIlIIIlIlIlIlllIIl", cb.className("net/minecraft/client/renderer/EntityRenderer"));
    }

    @Test
    void bundledVersionsMatchTestedOnes() {
        assertTrue(Mappings.bundledVersions().contains("1.8.9"));
    }
}
