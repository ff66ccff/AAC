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

    default double targetDistance() { return -1; }

    default double targetYaw() { return Double.NaN; }

    /** True when the crosshair points at a living entity. */
    boolean hasTarget();

    /** Nearby entities for the ESP/tracer overlay; empty when unsupported or not in world. */
    java.util.List<EspTarget> espTargets();

    default java.util.List<EspTarget> espTargets(RenderRequest request) {
        return espTargets();
    }

    /** Request line of sight only for overlays that cannot use the depth buffer. */
    default java.util.List<EspTarget> itemTargets(boolean checkVisibility) {
        return itemTargets();
    }

    default java.util.List<EspTarget> itemTargets() {
        return java.util.Collections.emptyList();
    }

    /** Loaded storage tile entities for Storage ESP; unsupported clients return no targets. */
    default java.util.List<EspTarget> storageTargets() {
        return java.util.Collections.emptyList();
    }

    /** Recent block render records, oldest first. Unsupported clients have no records. */
    default java.util.List<VanillaBridge.BlockRecord> blockRecords() {
        return java.util.Collections.emptyList();
    }

    /** Request line of sight only for overlays that cannot use the depth buffer. */
    default java.util.List<EspTarget> projectileTargets(boolean checkVisibility) {
        return projectileTargets();
    }

    default java.util.List<EspTarget> projectileTargets() {
        return java.util.Collections.emptyList();
    }

    /** Raw sidebar scoreboard lines, top to bottom; empty when no sidebar is shown. */
    default java.util.List<String> scoreboardLines() {
        return java.util.Collections.emptyList();
    }

    /** Connection latency in milliseconds, or -1 when unknown. */
    default int ping() {
        return -1;
    }

    double eyeX();
    double eyeY();
    double eyeZ();
    float cameraYaw();
    float cameraPitch();
    float fovDegrees();
}
