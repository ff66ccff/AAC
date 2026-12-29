package dev.aac.game;

import dev.aac.core.modules.hud.ArmorStatusModel;
import dev.aac.core.modules.hud.PotionStatusModel;

/**
 * Game-side data providers for the HUD models. Implemented by the 1.8.9 bridge
 * ({@link VanillaBridge}); clients without member-name mappings (CheatBreaker) leave the
 * defaults empty.
 */
interface HudSource {
    /** Fills the armor model from the player's equipment; clears slots when not in world. */
    void fillArmor(ArmorStatusModel model);

    /** Fills the potion model from the player's active effects; clears when not in world. */
    void fillPotions(PotionStatusModel model);

    /** Name of the entity under the crosshair, or null. */
    String targetName();

    /** Health of the crosshair entity, or -1 when unknown. */
    double targetHealth();

    /** True when the crosshair points at a living entity. */
    boolean hasTarget();

    /** Nearby entities for the ESP/tracer overlay; empty when unsupported or not in world. */
    java.util.List<EspTarget> espTargets();

    /** Recent block render records, oldest first. Unsupported clients have no records. */
    default java.util.List<VanillaBridge.BlockRecord> blockRecords() {
        return java.util.Collections.emptyList();
    }

    double eyeX();
    double eyeY();
    double eyeZ();
    float cameraYaw();
    float cameraPitch();
    float fovDegrees();
}
