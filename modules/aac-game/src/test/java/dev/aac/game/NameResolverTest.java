package dev.aac.game;

import dev.aac.api.Namespace;
import dev.aac.mapping.Mappings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NameResolverTest {

    @Test
    void namedModeIsIdentity() {
        NameResolver r = new NameResolver(NameResolver.Mode.NAMED, null);
        assertEquals("net/minecraft/entity/Entity", r.className("net/minecraft/entity/Entity"));
        assertEquals("posX", r.fieldName("net/minecraft/entity/Entity", "posX"));
        assertEquals("setSprinting", r.methodName("net/minecraft/entity/Entity", "setSprinting", "(Z)V"));
        assertEquals(Namespace.NAMED, r.namespace());
        assertTrue(r.hasMembers());
    }

    @Test
    void obfModeTranslatesClassesFieldsAndMethods() {
        NameResolver r = new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9"));
        assertEquals("ave", r.className("net/minecraft/client/Minecraft"));
        assertEquals("pk", r.className("net/minecraft/entity/Entity"));
        assertEquals("h", r.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertEquals("s", r.fieldName("net/minecraft/entity/Entity", "posX"));
        assertEquals("y", r.fieldName("net/minecraft/entity/Entity", "rotationYaw"));
        assertEquals("aw", r.methodName("net/minecraft/client/Minecraft", "clickMouse", "()V"));
        assertEquals("d", r.methodName("net/minecraft/entity/Entity", "setSprinting", "(Z)V"));
        assertEquals("h", r.fieldName("net/minecraft/client/settings/KeyBinding", "pressed"));
        assertEquals("ai", r.fieldName("net/minecraft/client/settings/GameSettings", "keyBindAttack"));
        assertNull(r.fieldName("net/minecraft/entity/Entity", "doesNotExist"));
        assertEquals(Namespace.OBF, r.namespace());
        assertTrue(r.hasMembers());
    }

    @Test
    void srgModeKeepsClassNamesAndUsesSrgMembers() {
        NameResolver r = new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9"));
        assertEquals("net/minecraft/entity/Entity", r.className("net/minecraft/entity/Entity"));
        assertEquals("field_71439_g", r.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertEquals("field_70165_t", r.fieldName("net/minecraft/entity/Entity", "posX"));
        assertEquals("func_147116_af", r.methodName("net/minecraft/client/Minecraft", "clickMouse", "()V"));
        assertEquals("func_70031_b", r.methodName("net/minecraft/entity/Entity", "setSprinting", "(Z)V"));
        assertEquals(Namespace.SRG, r.namespace());
    }

    @Test
    void cheatBreakerModeResolvesOnlyKnownClasses() {
        NameResolver r = new NameResolver(NameResolver.Mode.CB, null);
        assertEquals("IlIIIlIlIllIllIllIIllIlIl", r.className("net/minecraft/client/Minecraft"));
        assertNull(r.className("net/minecraft/entity/Entity"));
        assertNull(r.fieldName("net/minecraft/client/Minecraft", "thePlayer"));
        assertNull(r.methodName("net/minecraft/client/Minecraft", "runTick", "()V"));
        assertEquals(Namespace.CB, r.namespace());
        assertFalse(r.hasMembers());
    }

    @Test
    void descriptorParsingHandlesPrimitivesAndObjects() {
        assertArrayEquals(new String[0], VanillaBridge.descriptorToClassNames("()V"));
        assertArrayEquals(new String[]{"net/minecraft/util/IChatComponent"},
                VanillaBridge.descriptorToClassNames("(Lnet/minecraft/util/IChatComponent;)V"));
        assertArrayEquals(new String[]{"I", "net/minecraft/entity/Entity", "Z", "D"},
                VanillaBridge.descriptorToClassNames("(ILnet/minecraft/entity/Entity;ZD)F"));
    }

    @Test
    void modeDetectionFallsBackToObfForUnknownClasses() {
        assertEquals(NameResolver.Mode.OBF, NameResolver.detectMode(TopLevelLike.class));
    }

    @Test
    void nullModeDefaultsToNamedAndNullInputsStaySafe() {
        NameResolver r = new NameResolver(null, null);

        assertEquals(NameResolver.Mode.NAMED, r.mode());
        assertEquals(Namespace.NAMED, r.namespace());
        assertEquals("unknownField", r.fieldName("unknown/Owner", "unknownField"));
        assertEquals("unknownMethod", r.methodName("unknown/Owner", "unknownMethod", "()V"));
        assertNull(r.className(null));
        assertNull(r.fieldName(null, "field"));
        assertNull(r.fieldName("Owner", null));
        assertNull(r.methodName(null, "method", "()V"));
        assertNull(r.methodName("Owner", null, "()V"));
        assertNull(r.methodName("Owner", "method", null));
    }

    @Test
    void mappedModesHandleUnknownNamesAccordingToTheirRuntimeRules() {
        NameResolver obf = new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9"));
        assertEquals("unknown/Owner", obf.className("unknown/Owner"));
        assertNull(obf.fieldName("unknown/Owner", "unknownField"));
        assertNull(obf.methodName("unknown/Owner", "unknownMethod", "()V"));

        NameResolver srg = new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9"));
        assertEquals("unknown/Owner", srg.className("unknown/Owner"));
        assertNull(srg.fieldName("unknown/Owner", "unknownField"));
        assertNull(srg.methodName("unknown/Owner", "unknownMethod", "()V"));

        NameResolver cb = new NameResolver(NameResolver.Mode.CB, null);
        assertNull(cb.className("unknown/Owner"));
        assertNull(cb.fieldName("unknown/Owner", "unknownField"));
        assertNull(cb.methodName("unknown/Owner", "unknownMethod", "()V"));
    }

    private static final class TopLevelLike {
    }
}
