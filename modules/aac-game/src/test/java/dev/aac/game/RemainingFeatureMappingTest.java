package dev.aac.game;

import dev.aac.mapping.Mappings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Verifies that every member used by the new camera/cape/clear-water/blur paths resolves in 1.8.9. */
final class RemainingFeatureMappingTest {
    private static void requireFields(NameResolver names, String owner, String... fields) {
        for (String field : fields) {
            assertNotNull(names.fieldName(owner, field), names.mode() + " field " + owner + "#" + field);
        }
    }

    private static void requireMethods(NameResolver names, String owner, String method, String desc) {
        assertNotNull(names.methodName(owner, method, desc),
                names.mode() + " method " + owner + "#" + method + desc);
    }

    @Test
    void cameraAndViewMembersResolveInAllNamespaces() {
        NameResolver[] resolvers = {
                new NameResolver(NameResolver.Mode.NAMED, null),
                new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9")),
                new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9"))
        };
        for (NameResolver names : resolvers) {
            requireFields(names, "net/minecraft/client/Minecraft", "renderViewEntity");
            requireMethods(names, "net/minecraft/client/Minecraft", "setRenderViewEntity",
                    "(Lnet/minecraft/entity/Entity;)V");
            requireMethods(names, "net/minecraft/client/Minecraft", "getRenderViewEntity",
                    "()Lnet/minecraft/entity/Entity;");
            requireFields(names, "net/minecraft/entity/Entity",
                    "posX", "posY", "posZ", "prevPosX", "prevPosY", "prevPosZ",
                    "rotationYaw", "rotationPitch", "prevRotationYaw", "prevRotationPitch",
                    "worldObj", "onGround", "motionX");
            requireFields(names, "net/minecraft/client/settings/GameSettings",
                    "fovSetting", "thirdPersonView");
            requireFields(names, "net/minecraft/client/settings/KeyBinding", "keyCode", "pressed");
            requireMethods(names, "net/minecraft/world/World", "markBlockRangeForRenderUpdate",
                    "(IIIIII)V");
            requireMethods(names, "net/minecraft/client/entity/EntityOtherPlayerMP", "setPositionAndRotation2",
                    "(DDDFFIZ)V");
        }
    }

    @Test
    void silentWtapPacketAndSprintStateResolveInAllNamespaces() {
        NameResolver[] resolvers = {
                new NameResolver(NameResolver.Mode.NAMED, null),
                new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9")),
                new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9"))
        };
        for (NameResolver names : resolvers) {
            requireFields(names, "net/minecraft/client/entity/EntityPlayerSP", "serverSprintState");
            assertNotNull(names.className("net/minecraft/network/play/client/C0BPacketEntityAction"),
                    names.mode() + " C0BPacketEntityAction");
            assertNotNull(names.className("net/minecraft/network/play/client/C03PacketPlayer"),
                    names.mode() + " C03PacketPlayer");
            assertNotNull(names.className("net/minecraft/network/play/client/C03PacketPlayer$C05PacketPlayerLook"),
                    names.mode() + " C05PacketPlayerLook");
        }
    }

    @Test
    void clearWaterCapeAndBlurMembersResolveInAllNamespaces() {
        NameResolver[] resolvers = {
                new NameResolver(NameResolver.Mode.NAMED, null),
                new NameResolver(NameResolver.Mode.OBF, Mappings.forObf("1.8.9")),
                new NameResolver(NameResolver.Mode.SRG, Mappings.forSrg("1.8.9"))
        };
        for (NameResolver names : resolvers) {
            requireFields(names, "net/minecraft/client/renderer/EntityRenderer",
                    "fogColorRed", "fogColorGreen", "fogColorBlue");
            requireMethods(names, "net/minecraft/entity/Entity", "isInsideOfMaterial",
                    "(Lnet/minecraft/block/material/Material;)Z");
            requireFields(names, "net/minecraft/block/material/Material", "water");
            requireFields(names, "net/minecraft/potion/Potion", "waterBreathing");
            requireFields(names, "net/minecraft/entity/EntityLivingBase", "activePotionsMap");
            requireFields(names, "net/minecraft/client/network/NetworkPlayerInfo", "locationCape");
            requireMethods(names, "net/minecraft/client/entity/AbstractClientPlayer", "getPlayerInfo",
                    "()Lnet/minecraft/client/network/NetworkPlayerInfo;");
            requireMethods(names, "net/minecraft/client/renderer/texture/TextureManager", "loadTexture",
                    "(Lnet/minecraft/util/ResourceLocation;Lnet/minecraft/client/renderer/texture/ITextureObject;)Z");
            requireMethods(names, "net/minecraft/client/shader/Framebuffer", "bindFramebuffer", "(Z)V");
            requireMethods(names, "net/minecraft/client/shader/Framebuffer", "setFramebufferFilter", "(I)V");
            requireFields(names, "net/minecraft/client/shader/Framebuffer",
                    "framebufferWidth", "framebufferHeight", "framebufferTexture");
            requireMethods(names, "net/minecraft/client/Minecraft", "getFramebuffer",
                    "()Lnet/minecraft/client/shader/Framebuffer;");
        }
    }
}
