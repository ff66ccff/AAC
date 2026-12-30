package dev.aac.core.modules;

import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers the expanded render module settings and their decision logic. */
final class RenderSettingsExpansionTest {
    @Test
    void fullbrightSmoothRestoreAndTransitionSpeed() {
        FullbrightModule module = new FullbrightModule();
        module.setting("gamma").setNumber(11.0);
        module.setting("smooth").setBool(true);
        module.setting("transition_speed").setNumber(0.5);
        assertTrue(module.setting("transition_speed").isVisible());
        assertTrue(module.smoothGamma());
        assertEquals(6.0f, module.applySmoothGamma(1.0f, 1.0f), 0.0001f);
        assertEquals(8.5f, module.applySmoothGamma(6.0f, 1.0f), 0.0001f);
        module.setting("restore_gamma").setBool(false);
        assertFalse(module.gammaToApply(2.0f) < 2.0f);
        module.setting("smooth").setBool(false);
        assertFalse(module.setting("transition_speed").isVisible());
    }

    @Test
    void espTracersColorModesOriginFadeAndFilters() {
        EspTracersModule module = new EspTracersModule();
        module.setEnabled(true);
        assertEquals(0xFF00FF00, module.colorFor(10.0, 1.0));
        module.setting("color_mode").setMode("DISTANCE");
        assertEquals(0xFF00FF00, module.colorFor(0.0, 1.0));
        module.setting("far_color").setColor(0xFFFF0000);
        assertEquals(0xFFFF0000, module.colorFor(100.0, 1.0));
        module.setting("color_mode").setMode("RAINBOW");
        int rainbow = module.colorFor(12.0, 1.0);
        assertEquals(0xFF, rainbow >>> 24);
        module.setting("color_mode").setMode("HEALTH");
        assertNotEquals(module.colorFor(12.0, 0.0), module.colorFor(12.0, 1.0));
        module.setting("fade").setBool(true);
        assertEquals(0x40, module.colorForFade(64.0, 0.5) >>> 24);
        module.setting("fade").setBool(false);
        assertEquals(module.colorFor(64.0, 0.5), module.colorForFade(64.0, 0.5));
        assertEquals("BOTTOM", module.tracerOrigin());
        module.setting("tracer_origin").setMode("CROSSHAIR");
        assertTrue(module.originAtCrosshair());
        module.setting("tracer_origin").setMode("FEET");
        assertTrue(module.originAtFeet());
        assertEquals(128, module.maxTargets());
        module.setting("limit").setNumber(12.0);
        assertEquals(12, module.maxTargets());
        assertFalse(module.shouldDraw(10.0, true, true, true, false));
        module.setting("show_invisible").setBool(true);
        assertTrue(module.shouldDraw(10.0, true, true, true, false));
        assertFalse(module.shouldDraw(10.0, true, true, false, true));
        module.setting("render_self").setBool(true);
        assertTrue(module.shouldDraw(10.0, true, true, false, true));
        assertEquals(1.5f, module.width(), 0.0f);
    }

    @Test
    void hitboxesFiltersFillWidthAndInvisible() {
        HitboxesModule module = new HitboxesModule();
        module.setEnabled(true);
        assertTrue(module.outline());
        assertFalse(module.fill());
        assertFalse(module.setting("opacity").isVisible());
        module.setting("fill").setBool(true);
        assertTrue(module.setting("opacity").isVisible());
        module.setting("opacity").setNumber(0.5);
        assertEquals(0x80FF0000, module.fillColor());
        module.setting("width").setNumber(3.0);
        assertEquals(3.0f, module.lineWidth(), 0.0f);
        assertTrue(module.shouldDraw(true, false));
        module.setting("through_walls").setBool(false);
        assertFalse(module.shouldDraw(true, false));
        module.setting("show_invisible").setBool(false);
        assertFalse(module.shouldDraw(true, true, true));
        module.setting("show_invisible").setBool(true);
        assertTrue(module.shouldDraw(true, true, true));
    }

    @Test
    void pitchLockLockPitchSmoothAndInvert() {
        PitchLockModule module = new PitchLockModule();
        module.setEnabled(true);
        module.setting("mode").setMode("LOCK");
        assertTrue(module.setting("lock_pitch").isVisible());
        module.setting("lock_pitch").setNumber(15.0);
        assertEquals(15.0f, module.lockPitch(), 0.0f);
        assertEquals(15.0f, module.applyPitch(40.0f), 0.0f);
        module.setting("smooth").setBool(true);
        module.setting("smooth_speed").setNumber(0.5);
        assertTrue(module.setting("smooth_speed").isVisible());
        assertEquals(10.0f, module.applySmoothPitch(40.0f, 5.0f), 0.0001f);
        module.setting("smooth").setBool(false);
        assertEquals(15.0f, module.applySmoothPitch(40.0f, 5.0f), 0.0f);
        module.setting("invert").setBool(true);
        assertEquals(-15.0f, module.applyPitch(40.0f), 0.0f);
        module.setting("mode").setMode("OFF");
        assertEquals(20.0f, module.applyPitch(20.0f), 0.0f);
    }

    @Test
    void chamsPassSelfInvisibleOutlineAndDistance() {
        ChamsModule module = new ChamsModule();
        module.setEnabled(true);
        assertTrue(module.renderVisiblePass());
        assertTrue(module.renderHiddenPass());
        assertEquals("BOTH", module.passName());
        module.setting("pass").setMode("VISIBLE");
        assertTrue(module.renderVisiblePass());
        assertFalse(module.renderHiddenPass());
        assertEquals("VISIBLE", module.passName());
        module.setting("outline").setBool(true);
        module.setting("outline_width").setNumber(2.5);
        assertTrue(module.setting("outline_width").isVisible());
        assertTrue(module.outline());
        assertEquals(2.5f, module.outlineWidth(), 0.0f);
        assertTrue(module.fill());
        module.setting("fill").setBool(false);
        assertFalse(module.fill());
        module.setting("render_self").setBool(false);
        assertFalse(module.shouldRender(true, false, true, 4.0));
        assertTrue(module.shouldRender(true, false, false, 4.0));
        module.setting("show_invisible").setBool(false);
        assertFalse(module.shouldRender(true, true, false, 4.0));
        assertEquals(128.0, module.setting("distance").asNumber());
        module.setting("distance").setNumber(16.0);
        assertFalse(module.shouldRender(true, false, false, 20.0));
    }

    @Test
    void xrayCustomListBlacklistRangeAndRenderFlags() {
        XrayModule module = new XrayModule();
        module.setEnabled(true);
        module.setting("list").setText("minecraft:ancient_debris, nether_gold_ore");
        assertTrue(module.inCustomList("ancient_debris"));
        assertTrue(module.inCustomList("minecraft:nether_gold_ore"));
        assertFalse(module.inCustomList("minecraft:diamond_ore"));
        assertTrue(module.shouldShow("minecraft:ancient_debris", true));
        assertFalse(module.shouldShow("minecraft:diamond_ore", true));
        module.setting("blacklist").setBool(true);
        assertTrue(module.blacklist());
        assertFalse(module.shouldShow("minecraft:ancient_debris", true));
        assertTrue(module.shouldShow("minecraft:diamond_ore", true));
        assertEquals(64.0, module.range());
        assertEquals(1.0, module.interval());
        module.setting("range").setNumber(80.0);
        module.setting("interval").setNumber(0.5);
        assertEquals(80.0, module.range());
        assertEquals(0.5, module.interval());
        assertTrue(module.outline());
        assertTrue(module.fill());
        assertFalse(module.tracers());
        module.setting("opacity").setNumber(0.5);
        assertEquals(0.5f, module.opacity(), 0.0f);
        assertEquals("stone", XrayModule.normalize(" STONE "));
    }

    @Test
    void storageEspColorsFadeOpenedAndLimit() {
        StorageEspModule module = new StorageEspModule();
        module.setEnabled(true);
        module.setting("color_mode").setMode("STATIC");
        module.setting("color").setColor(0xFF112233);
        assertEquals(0xFF112233, module.colorFor("minecraft:chest"));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor("minecraft:chest") >>> 24);
        module.setting("color_mode").setMode("CATEGORY");
        assertEquals(0xFFFFAA00, module.colorFor("minecraft:chest"));
        module.setting("fade").setBool(true);
        int faded = module.colorFor("minecraft:chest", 48.0);
        assertEquals(0x40, faded >>> 24);
        assertEquals("CATEGORY", module.colorModeName());
        module.setting("limit").setNumber(20.0);
        assertEquals(20, module.maxBlocks());
        module.setting("labels").setBool(true);
        module.setting("ignore_opened").setBool(true);
        assertTrue(module.labels());
        assertTrue(module.ignoreOpened());
        assertFalse(module.shouldDraw("minecraft:chest", 10.0, true));
        assertTrue(module.shouldDraw("minecraft:chest", 10.0, false));
    }

    @Test
    void itemEspColorsFadeAndDisplayFlags() {
        ItemEspModule module = new ItemEspModule();
        module.setEnabled(true);
        assertEquals(0xFFFFFF00, module.colorFor("minecraft:diamond", 8.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor("minecraft:diamond", 8.0) >>> 24);
        assertEquals("RAINBOW", module.colorModeName());
        module.setting("color_mode").setMode("STATIC");
        module.setting("fade").setBool(true);
        assertEquals(0x9F, module.colorFor("minecraft:diamond", 16.0) >>> 24);
        module.setting("limit").setNumber(40.0);
        assertEquals(40, module.limit());
        assertTrue(module.showCount());
        assertTrue(module.showName());
        assertTrue(module.throughWalls());
        module.setting("show_count").setBool(false);
        module.setting("show_name").setBool(false);
        module.setting("through_walls").setBool(false);
        assertFalse(module.showCount());
        assertFalse(module.showName());
        assertFalse(module.throughWalls());
    }

    @Test
    void bedPlatesScaleBackgroundAndLimits() {
        BedPlatesModule module = new BedPlatesModule();
        module.setting("scale").setNumber(1.5);
        assertEquals(1.5f, module.scale(), 0.0f);
        assertTrue(module.background());
        module.setting("opacity").setNumber(0.4);
        assertEquals(0.4f, module.backgroundOpacity(), 0.0f);
        module.setting("background").setBool(false);
        assertFalse(module.setting("opacity").isVisible());
        assertEquals(0xFF55FFFF, module.color());
        assertTrue(module.showDistance());
        module.setting("max_count").setNumber(12.0);
        assertEquals(12, module.maxCount());
        module.setting("outline").setBool(true);
        assertTrue(module.outline());
    }

    @Test
    void trajectoriesColorsWidthImpactAndRange() {
        TrajectoriesModule module = new TrajectoriesModule();
        module.setEnabled(true);
        assertEquals(0xFF66CCFF, module.colorFor(10.0));
        module.setting("color_mode").setMode("DISTANCE");
        module.setting("far_color").setColor(0xFF000000);
        assertEquals(0xFF66CCFF, module.colorFor(0.0));
        assertEquals(0xFF000000, module.colorFor(200.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor(10.0) >>> 24);
        module.setting("width").setNumber(3.0);
        assertEquals(3.0f, module.lineWidth(), 0.0f);
        assertTrue(module.showImpact());
        module.setting("show_impact").setBool(false);
        assertFalse(module.showImpact());
        module.setting("distance").setNumber(128.0);
        assertEquals(128.0, module.distance());
        module.setting("cull_behind").setBool(true);
        assertTrue(module.cullBehind());
        assertTrue(module.onlyWhileHolding());
        assertEquals(240, module.sample(0, 0, 0, 0, 0, 0, 0).length);
    }

    @Test
    void freeLookPerspectivePitchLimitAndInvert() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = 0.0f;
        game.pitch = 0.0f;
        assertFalse(module.frontPerspective());
        module.setting("perspective").setMode("FRONT");
        assertTrue(module.frontPerspective());
        assertEquals("FRONT", module.perspectiveName());
        module.onKey(true, game);
        assertEquals(90.0f, module.onMouse(0.0f, 200.0f, game)[1], 0.0001f);
        module.setting("no_pitch_limit").setBool(true);
        assertTrue(module.noPitchLimit());
        assertEquals(200.0f, module.onMouse(0.0f, 200.0f, game)[1], 0.0001f);
        module.setting("invert_y").setBool(true);
        assertTrue(module.invertY());
        assertEquals(-20.0f, module.onMouse(0.0f, 20.0f, game)[1], 0.0001f);
        assertEquals(1.0f, module.sensitivity(), 0.0f);
    }

    @Test
    void nametagsArmorItemsBackgroundBorderAndRange() {
        NametagsModule module = new NametagsModule();
        module.setEnabled(true);
        assertFalse(module.showArmor());
        assertFalse(module.showItems());
        assertEquals(3, module.lines("Alex", 10.0, 20.0, 5.0, 7, "Sword").size());
        module.setting("show_armor").setBool(true);
        module.setting("show_items").setBool(true);
        assertTrue(module.showArmor());
        assertTrue(module.showItems());
        assertEquals(5, module.lines("Alex", 10.0, 20.0, 5.0, 7, "Sword").size());
        module.setting("opacity").setNumber(0.5);
        assertEquals(0x80000000, module.backgroundColor());
        assertEquals(0.5f, module.backgroundOpacity(), 0.0f);
        assertFalse(module.border());
        module.setting("border").setBool(true);
        module.setting("border_width").setNumber(2.0);
        assertTrue(module.border());
        assertTrue(module.setting("border_width").isVisible());
        assertEquals(2.0f, module.borderWidth(), 0.0f);
        module.setting("range").setNumber(32.0);
        assertTrue(module.visibleAt(32.0));
        assertFalse(module.visibleAt(33.0));
        assertEquals(32.0, module.range());
        assertEquals(1.0f, module.scale(), 0.0f);
    }

    @Test
    void clearWaterFogDistanceAndDepthFade() {
        ClearWaterModule module = new ClearWaterModule();
        module.setEnabled(true);
        assertTrue(module.affectFog());
        assertEquals(0.0f, module.waterFogDensity(), 0.0f);
        module.setting("affect_fog").setBool(false);
        assertEquals(1.0f, module.waterFogDensity(), 0.0f);
        assertFalse(module.affectFog());
        module.setting("fog_start").setNumber(0.2);
        module.setting("fog_end").setNumber(96.0);
        assertEquals(0.2f, module.fogStart(), 0.0f);
        assertEquals(96.0f, module.fogEnd(), 0.0f);
        module.setting("depth_fade").setBool(true);
        assertTrue(module.setting("fade_distance").isVisible());
        module.setting("fade_distance").setNumber(32.0);
        assertEquals(0xFF3355FF, module.tintFor(0.0));
        assertEquals(0x33, module.tintFor(32.0) >>> 24);
        assertTrue(module.depthFade());
        assertEquals(32.0f, module.fadeDistance(), 0.0f);
    }

    @Test
    void blockOverlaySeparateOutlineSideOnlyAndSmoothing() {
        BlockOverlayModule module = new BlockOverlayModule();
        assertEquals(0xFF00FFFF, module.outlineColor());
        assertFalse(module.setting("outline_color").isVisible());
        module.setting("separate_outline").setBool(true);
        module.setting("outline_color").setColor(0xFF112233);
        assertTrue(module.setting("outline_color").isVisible());
        assertEquals(0xFF112233, module.outlineColor());
        module.setting("color").setColor(0x80ABCDEF);
        module.setting("opacity").setNumber(1.0);
        assertEquals(0x80ABCDEF, module.fillColor());
        assertFalse(module.sideOnly());
        module.setting("side_only").setBool(true);
        assertTrue(module.sideOnly());
        assertTrue(module.throughWalls());
        module.setting("through_walls").setBool(false);
        assertFalse(module.throughWalls());
        module.setting("smooth").setBool(true);
        module.setting("smooth_time").setNumber(250.0);
        assertTrue(module.setting("smooth_time").isVisible());
        assertTrue(module.smooth());
        assertEquals(250L, module.smoothTimeMs());
    }

    @Test
    void hitColorOpacityBlendFilters() {
        HitColorModule module = new HitColorModule();
        module.setEnabled(true);
        module.setting("opacity").setNumber(0.5);
        assertEquals(0x80FF3333, module.colorFor(false));
        assertEquals(0x80FFAA00, module.colorFor(true));
        assertEquals(0.5f, module.opacity(), 0.0f);
        module.setting("opacity").setNumber(1.0);
        assertFalse(module.blend());
        module.setting("blend").setBool(true);
        module.setting("blend_ticks").setNumber(8.0);
        assertTrue(module.setting("blend_ticks").isVisible());
        assertTrue(module.blend());
        assertEquals(ColorUtil.lerp(0xFFFF3333, 0xFFFFAA00, 0.5f), module.colorFor(true, 4));
        assertEquals(0xFFFF3333, module.colorFor(false, 4));
        assertTrue(module.fill());
        module.setting("fill").setBool(false);
        assertFalse(module.fill());
        module.setting("players_only").setBool(true);
        assertTrue(module.playersOnly());
        assertTrue(module.shouldApply(true));
        assertFalse(module.shouldApply(false));
    }

    @Test
    void inventoryBlurColorFadeAndMaxLevels() {
        InventoryBlurModule module = new InventoryBlurModule();
        module.setEnabled(true);
        assertEquals(0xFF000000, module.color());
        module.setting("color").setColor(0x80112233);
        assertEquals(0x80112233, module.color());
        module.setting("max_levels").setNumber(1.0);
        assertEquals(1, module.blurLevels());
        assertEquals(1, module.maxLevels());
        module.setting("max_levels").setNumber(5.0);
        assertEquals(3, module.blurLevels());
        assertFalse(module.fade());
        module.setting("fade").setBool(true);
        module.setting("fade_speed").setNumber(0.25);
        assertTrue(module.setting("fade_speed").isVisible());
        assertTrue(module.fade());
        assertEquals(0.25f, module.fadeAlpha(0.0f, true, 1.0f), 0.0001f);
        assertEquals(0.3f, module.renderAlpha(), 0.0001f);
        module.setting("mode").setMode("DIM");
        module.setting("opacity").setNumber(0.8);
        assertEquals(0.8f, module.fadeAlpha(0.0f, true, 4.0f), 0.0001f);
        assertEquals(0.0f, module.fadeAlpha(0.8f, false, 4.0f), 0.0001f);
    }

    @Test
    void playerEspColorModesOpacityAndFilters() {
        PlayerEspModule module = new PlayerEspModule();
        module.setEnabled(true);
        assertEquals(0xFFFF5555, module.colorFor(10.0, 1.0));
        module.setting("opacity").setNumber(0.5);
        assertEquals(0x80FF5555, module.colorFor(10.0, 1.0));
        module.setting("color_mode").setMode("DISTANCE");
        module.setting("far_color").setColor(0xFF000000);
        assertEquals(0x80000000, module.colorFor(200.0, 1.0));
        module.setting("opacity").setNumber(1.0);
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor(10.0, 1.0) >>> 24);
        module.setting("color_mode").setMode("HEALTH");
        assertNotEquals(module.colorFor(10.0, 0.0), module.colorFor(10.0, 1.0));
        module.setting("through_walls").setBool(false);
        assertFalse(module.shouldDraw(true, 10.0, false, false, false));
        module.setting("through_walls").setBool(true);
        module.setting("show_invisible").setBool(false);
        assertFalse(module.shouldDraw(true, 10.0, true, true, false));
        module.setting("render_self").setBool(false);
        assertFalse(module.shouldDraw(true, 10.0, true, false, true));
        assertFalse(module.showHealth());
        module.setting("show_health").setBool(true);
        assertTrue(module.showHealth());
        assertEquals(1.0f, module.scale(), 0.0f);
        assertEquals(1.0f, module.opacity(), 0.0001f);
    }

    @Test
    void blockEspColorModesBlockListWidthAndFade() {
        BlockEspModule module = new BlockEspModule();
        module.setEnabled(true);
        assertEquals(0xFF00FF88, module.colorFor(10.0));
        module.setting("color_mode").setMode("DISTANCE");
        module.setting("far_color").setColor(0xFF000000);
        assertEquals(0xFF000000, module.colorFor(100.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor(10.0) >>> 24);
        module.setting("list").setText("diamond_ore, minecraft:ancient_debris");
        assertTrue(module.matchesBlock("minecraft:diamond_ore"));
        assertTrue(module.matchesBlock("minecraft:ancient_debris"));
        assertFalse(module.matchesBlock("minecraft:stone"));
        module.setting("blacklist").setBool(true);
        assertFalse(module.matchesBlock("minecraft:diamond_ore"));
        assertTrue(module.matchesBlock("minecraft:stone"));
        module.setting("list").setText("");
        assertTrue(module.matchesBlock(null));
        module.setting("width").setNumber(3.5);
        assertEquals(3.5f, module.lineWidth(), 0.0f);
        module.setting("merge_adjacent").setBool(true);
        module.setting("tracers").setBool(true);
        assertTrue(module.mergeAdjacent());
        assertTrue(module.tracers());
        assertEquals("RAINBOW", module.colorModeName());
    }

    @Test
    void capeScaleColorVisibilityAndExistingCape() {
        CapeModule module = new CapeModule();
        module.setEnabled(true);
        module.setting("mode").setMode("CUSTOM");
        module.setting("url").setText("https://example.test/cape.png");
        module.setting("scale").setNumber(1.5);
        assertEquals(1.5f, module.scale(), 0.0f);
        assertEquals(0xFFFFFFFF, module.color());
        module.setting("color").setColor(0xFF112233);
        assertEquals(0xFF112233, module.color());
        assertTrue(module.showSelf());
        assertTrue(module.showOthers());
        module.setting("show_self").setBool(false);
        assertFalse(module.isVisibleFor(false, true));
        assertTrue(module.isVisibleFor(false, false));
        module.setting("show_others").setBool(false);
        assertFalse(module.isVisibleFor(false, false));
        module.setting("mode").setMode("MOJANG");
        assertTrue(module.keepExistingCape(true));
        module.setting("keep_existing").setBool(false);
        assertFalse(module.keepExistingCape(true));
        assertTrue(module.sway());
        module.setting("sway").setBool(false);
        assertFalse(module.sway());
    }

    @Test
    void searchColorModeCaseSensitiveAndMarkers() {
        SearchModule module = new SearchModule();
        module.setEnabled(true);
        assertEquals(0xFFFFD454, module.color());
        assertEquals(0xFFFFD454, module.colorFor(10.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor(10.0) >>> 24);
        module.setting("limit").setNumber(32.0);
        module.setting("width").setNumber(3.0);
        assertEquals(32, module.limit());
        assertEquals(3.0f, module.lineWidth(), 0.0f);
        assertTrue(module.showDistance());
        module.setting("show_distance").setBool(false);
        assertFalse(module.showDistance());
        assertTrue(module.throughWalls());
        module.setting("through_walls").setBool(false);
        assertFalse(module.throughWalls());
        assertFalse(module.caseSensitive());
        module.setting("list").setText("minecraft:Diamond_Ore");
        assertTrue(module.matches("minecraft:diamond_ore"));
        module.setting("case_sensitive").setBool(true);
        assertTrue(module.caseSensitive());
        assertFalse(module.matches("minecraft:diamond_ore"));
        assertTrue(module.matches("minecraft:Diamond_Ore"));
        assertEquals(64.0, module.distance());
        assertEquals(100.0, module.chance());
        assertEquals("RAINBOW", module.colorModeName());
    }

    @Test
    void antiDebuffFiltersAndAlert() {
        AntiDebuffModule module = new AntiDebuffModule();
        module.setEnabled(true);
        assertTrue(module.hideBlindness());
        assertTrue(module.hideNausea());
        assertTrue(module.hidePoison());
        assertTrue(module.hideSlowness());
        assertFalse(module.alertInChat());
        module.setting("hide_poison").setBool(false);
        assertFalse(module.shouldHide("poison", false));
        module.setting("hide_blindness").setBool(false);
        assertFalse(module.shouldHide("blindness", false));
        module.setting("hide_nausea").setBool(false);
        assertFalse(module.shouldHide("nausea", false));
        module.setting("hide_nausea").setBool(true);
        assertTrue(module.shouldHide("confusion", false));
        module.setting("hide_slowness").setBool(false);
        assertFalse(module.shouldHide("slowness", false));
        assertTrue(module.shouldHide("wither", false));
        module.setting("alert_in_chat").setBool(true);
        assertTrue(module.alertInChat());
        assertFalse(module.hidePoison());
        assertEquals("HIDE", module.modeName());
    }

    @Test
    void freeCamVerticalSpeedDamageDisableAndPermissions() {
        FreeCamModule module = new FreeCamModule();
        module.setEnabled(true);
        module.onKey(true);
        module.setting("vertical_speed").setNumber(2.0);
        module.setPosition(0.0, 0.0, 0.0);
        module.step(0.0f, 0.0, 0.0, 1.0);
        assertEquals(0.215 * 2.0, module.position()[1], 0.0001);
        assertEquals(2.0f, module.verticalSpeed(), 0.0f);
        assertTrue(module.showHand());
        module.setting("show_hand").setBool(false);
        assertFalse(module.showHand());
        assertTrue(module.allowInteract());
        assertTrue(module.allowPlacing());
        assertTrue(module.allowChatting());
        module.setting("allow_interact").setBool(false);
        module.setting("allow_placing").setBool(false);
        module.setting("allow_chatting").setBool(false);
        assertFalse(module.allowInteract());
        assertFalse(module.allowPlacing());
        assertFalse(module.allowChatting());
        assertFalse(module.tracers());
        module.setting("disable_on_damage").setBool(true);
        module.onDamage(new FakeGame());
        assertFalse(module.isEnabled());
        assertFalse(module.isActive());
    }

    @Test
    void projectilesFireballsTridentsColorsAndLimit() {
        ProjectilesModule module = new ProjectilesModule();
        module.setEnabled(true);
        assertFalse(module.shouldDraw("minecraft:fireball", 10.0));
        module.setting("fireballs").setBool(true);
        assertTrue(module.shouldDraw("minecraft:fireball", 10.0));
        assertFalse(module.shouldDraw("trident", 10.0));
        module.setting("tridents").setBool(true);
        assertTrue(module.shouldDraw("trident", 10.0));
        module.setting("color_mode").setMode("TYPE");
        assertEquals(0xFFFFAA00, module.colorFor("arrow", 10.0));
        assertEquals(0xFF00E5FF, module.colorFor("ender_pearl", 10.0));
        assertEquals(0xFFFF5500, module.colorFor("fireball", 10.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor("arrow", 10.0) >>> 24);
        module.setting("color_mode").setMode("STATIC");
        module.setting("fade").setBool(true);
        assertEquals(0x9F, module.colorFor("arrow", 24.0) >>> 24);
        module.setting("limit").setNumber(32.0);
        assertEquals(32, module.limit());
        assertTrue(module.throughWalls());
        module.setting("through_walls").setBool(false);
        assertFalse(module.throughWalls());
        assertEquals("STATIC", module.colorModeName());
        assertTrue(module.fade());
    }

    @Test
    void spawnerColorFadeLimitAndAlert() {
        SpawnerFinderModule module = new SpawnerFinderModule();
        module.setEnabled(true);
        assertEquals(0xFFFF5555, module.colorFor(10.0));
        module.setting("color_mode").setMode("RAINBOW");
        assertEquals(0xFF, module.colorFor(10.0) >>> 24);
        module.setting("color_mode").setMode("STATIC");
        module.setting("fade").setBool(true);
        int faded = module.colorFor(64.0);
        assertEquals(0x40, faded >>> 24);
        module.setting("limit").setNumber(16.0);
        assertEquals(16, module.limit());
        assertTrue(module.showDistance());
        module.setting("show_distance").setBool(false);
        assertFalse(module.showDistance());
        module.setting("width").setNumber(3.0);
        assertEquals(3.0f, module.lineWidth(), 0.0f);
        assertFalse(module.alert());
        module.setting("alert").setBool(true);
        assertTrue(module.alert());
        assertEquals("STATIC", module.colorModeName());
        assertTrue(module.fade());
    }

    @Test
    void rearviewHeightPitchSmoothDamageAndHand() {
        RearviewModule module = new RearviewModule();
        module.setEnabled(true);
        module.onKey(true);
        module.setting("height").setNumber(2.0);
        double[] offset = module.cameraOffset(0.0);
        assertEquals(0.0, offset[0], 0.0001);
        assertEquals(2.0, offset[1], 0.0001);
        assertEquals(4.0, offset[2], 0.0001);
        assertEquals(2.0, module.height(), 0.0);
        module.setting("pitch_offset").setNumber(10.0);
        assertEquals(20.0f, module.cameraPitch(10.0f), 0.0f);
        module.setting("pitch_offset").setNumber(45.0);
        assertEquals(90.0f, module.cameraPitch(50.0f), 0.0f);
        assertFalse(module.smooth());
        module.setting("smooth").setBool(true);
        module.setting("smooth_speed").setNumber(0.5);
        assertTrue(module.setting("smooth_speed").isVisible());
        assertTrue(module.smooth());
        assertEquals(5.0f, module.smoothValue(0.0f, 10.0f), 0.0001f);
        module.setting("smooth").setBool(false);
        assertEquals(10.0f, module.smoothValue(0.0f, 10.0f), 0.0f);
        assertEquals(45.0f, module.pitchOffset(), 0.0f);
        assertFalse(module.showHand());
        module.setting("show_hand").setBool(true);
        assertTrue(module.showHand());
        module.setting("disable_on_damage").setBool(true);
        module.onDamage(new FakeGame());
        assertFalse(module.isEnabled());
        assertFalse(module.isActive());
        assertEquals(Setting.Kind.NUMBER, module.setting("height").kind());
    }
}
