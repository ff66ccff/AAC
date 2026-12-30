package dev.aac.core.modules;

import dev.aac.core.hud.KeystrokesLayout;
import dev.aac.core.human.Rng;
import dev.aac.core.modules.hud.ArmorStatusModel;
import dev.aac.core.modules.hud.CoordsFpsModel;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.MacroModel;
import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.modules.hud.ScoreboardModel;
import dev.aac.core.modules.hud.TargetIndicatorModel;
import dev.aac.core.modules.hud.TextGuiModel;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the expanded HUD module settings and their model wiring. */
class HudSettingsExpansionTest {
    @Test
    void targetIndicatorModelOptionsAndStyleAccessors() {
        TargetIndicatorModule module = new TargetIndicatorModule();
        assertEquals(HudLayout.Anchor.TOP_CENTER, module.anchor());
        assertTrue(module.showName());
        assertTrue(module.showBackground());
        assertTrue(module.showShadow());
        assertEquals("STATIC", module.colorMode());
        assertEquals(0xFFFF5555, module.resolvedColor(0.1));

        module.setting("show_name").setBool(false);
        module.setting("decimals").setNumber(2);
        TargetIndicatorModel model = module.model();
        assertFalse(model.showName());
        assertEquals(2, model.decimals());
        assertEquals("16.54hp 12.34m [46\u00B0]",
                model.build("Steve", 16.54, 12.34, 45.6).line);

        module.setting("color_mode").setMode("HEALTH");
        assertEquals(0xFFEB5757, module.resolvedColor(0.1));
        assertEquals(0xFFF2C94C, module.resolvedColor(0.3));
        assertEquals(0xFF6FCF97, module.resolvedColor(0.8));
        module.setting("anchor").setMode("BOTTOM_LEFT");
        assertEquals(HudLayout.Anchor.BOTTOM_LEFT, module.anchor());
        module.setting("offset_x").setNumber(12);
        module.setting("offset_y").setNumber(-8);
        assertEquals(12, module.offsetX());
        assertEquals(-8, module.offsetY());
    }

    @Test
    void potionStatusWiresAmplifierSortLimitAndAmbient() {
        PotionStatusModule module = new PotionStatusModule();
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Strength", 1, 1660, false));
        model.set(new PotionStatusModel.Effect("Haste", 0, 200, true));
        model.set(new PotionStatusModel.Effect("Speed", 2, 600, false));
        module.setEnabled(true);

        assertEquals(Arrays.asList("Haste I 0:10 (ambient)", "Speed III 0:30",
                "Strength II 1:23"), module.lines(model));

        module.setting("show_amplifier").setBool(false);
        module.setting("ambient").setBool(false);
        module.setting("max_effects").setNumber(1);
        module.setting("sort_by_duration").setBool(true);
        assertEquals(Collections.singletonList("Speed 0:30"), module.lines(model));
        assertTrue(module.showAmplifier() == false);
        assertEquals(1, module.maxEffects());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
    }

    @Test
    void armorStatusWiresLabelsDurabilityAndStyle() {
        ArmorStatusModule module = new ArmorStatusModule();
        ArmorStatusModel model = new ArmorStatusModel();
        model.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET,
                "Helmet", 50, 100));
        module.setEnabled(true);

        module.setting("show_labels").setBool(false);
        module.setting("show_percent_sign").setBool(false);
        module.setting("show_durability").setBool(true);
        assertEquals(Collections.singletonList("50 50/100 [=====-----]"), module.lines(model));
        assertFalse(module.showLabels());
        assertFalse(module.showPercentSign());
        assertTrue(module.showDurability());
        assertEquals(HudLayout.Anchor.TOP_RIGHT, module.anchor());
    }

    @Test
    void textGuiSortLowercaseAndStyle() {
        TextGuiModule module = new TextGuiModule();
        List<TextGuiModel.ModuleView> views = Arrays.asList(
                new TextGuiModel.ModuleView("a", "Zeta", "Combat", 1),
                new TextGuiModel.ModuleView("b", "Alpha", "Movement", 2),
                new TextGuiModel.ModuleView("c", "Beta", "Combat", 3));

        module.setting("show_category").setBool(false);
        module.setting("sort").setMode("ALPHABETICAL");
        module.setting("lowercase").setBool(true);
        List<TextGuiModel.Entry> entries = module.model().entries(views);
        assertEquals(Arrays.asList("alpha", "beta", "zeta"),
                Arrays.asList(entries.get(0).name, entries.get(1).name, entries.get(2).name));

        module.setting("sort").setMode("LENGTH");
        module.setting("lowercase").setBool(false);
        entries = module.model().entries(views);
        assertEquals("Alpha", entries.get(0).name);
        assertEquals("Beta", entries.get(1).name);
        assertEquals("Zeta", entries.get(2).name);
        assertEquals("LENGTH", module.sortMode());
        assertTrue(module.showBackground());
        assertEquals(HudLayout.Anchor.TOP_RIGHT, module.anchor());
    }

    @Test
    void radarRotationAndDisplayAccessors() {
        RadarModule module = new RadarModule();
        module.setEnabled(true);
        assertEquals(90.0, module.blip("right", 0, 0, 0, 0f, 10, 0, 0, true).angleDeg, 1e-9);

        module.setting("rotate_with_player").setBool(false);
        assertEquals(90.0, module.blip("right", 0, 0, 0, 90f, 10, 0, 0, true).angleDeg, 1e-9);
        module.setting("rotate_with_player").setBool(true);
        assertEquals(0.0, module.blip("right", 0, 0, 0, 90f, 10, 0, 0, true).angleDeg, 1e-9);

        module.setting("show_tracers").setBool(true);
        module.setting("show_crosshair").setBool(false);
        module.setting("show_names").setBool(true);
        module.setting("background").setBool(false);
        module.setting("dot_size").setNumber(5);
        module.setting("anchor").setMode("TOP_LEFT");
        assertTrue(module.showTracers());
        assertFalse(module.showCrosshair());
        assertTrue(module.showNames());
        assertFalse(module.showBackground());
        assertEquals(5, module.dotSize());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
    }

    @Test
    void compassDegreeToggleAndStyleAccessors() {
        CompassModule module = new CompassModule();
        module.setEnabled(true);
        assertEquals("Facing W (90)", module.header(90.0f));
        module.setting("show_degrees").setBool(false);
        assertEquals("Facing W", module.header(90.0f));
        module.setting("show_ticks").setBool(false);
        module.setting("marker_color").setColor(0xFF00FF00);
        module.setting("opacity").setNumber(0.5);
        assertFalse(module.showDegrees());
        assertFalse(module.showTicks());
        assertEquals(0xFF00FF00, module.markerColor());
        assertEquals(0.5, module.opacity());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
        assertEquals(1.0, module.scale(), 0.0);
    }

    @Test
    void keystrokesMouseToggleAndKeySize() {
        KeystrokesModule module = new KeystrokesModule();
        module.setEnabled(true);
        module.setting("show_mouse").setBool(false);
        List<KeystrokesLayout.KeyBox> boxes = module.boxes(0, 0, module.keySize(), 2);
        assertEquals(5, boxes.size());
        for (KeystrokesLayout.KeyBox box : boxes) {
            assertFalse("LMB".equals(box.label) || "RMB".equals(box.label));
        }
        assertEquals(16, module.keySize());
        module.setting("key_size").setNumber(22);
        module.setting("show_mouse").setBool(true);
        module.setting("outline").setBool(false);
        module.setting("background").setBool(false);
        module.setting("shadow").setBool(false);
        module.setting("animation").setBool(false);
        assertEquals(22, module.keySize());
        assertEquals(7, module.boxes(0, 0, module.keySize(), 2).size());
        assertFalse(module.outline());
        assertFalse(module.showBackground());
        assertFalse(module.showShadow());
        assertFalse(module.animation());
        assertEquals(HudLayout.Anchor.BOTTOM_LEFT, module.anchor());
        assertEquals(0, module.offsetX());
        assertEquals(0, module.offsetY());
    }

    @Test
    void clockSecondsDateAndStyleOptions() {
        ClockModule clock = new ClockModule();
        clock.setEnabled(true);
        clock.setting("show_seconds").setBool(false);
        assertEquals("00:00", clock.line(0L));
        clock.setting("mode").setMode("12H");
        assertEquals("12:00 AM", clock.line(0L));
        clock.setting("mode").setMode("24H");
        clock.setting("show_date").setBool(true);
        clock.setting("date_format").setText("yyyy/MM/dd");
        assertEquals("00:00 1970/01/01", clock.line(0L));
        assertFalse(clock.showSeconds());
        assertTrue(clock.showDate());
        assertEquals("yyyy/MM/dd", clock.dateFormat());
        assertFalse(clock.systemTimezone());
        assertEquals(0xFFFFFFFF, clock.color());
        assertEquals(HudLayout.Anchor.TOP_LEFT, clock.anchor());
        assertEquals(10, clock.fontSize());
    }

    @Test
    void coordsFpsPingIntegerFormatAndLabels() {
        CoordsFpsModule module = new CoordsFpsModule();
        module.setEnabled(true);
        module.setting("show_ping").setBool(true);
        module.setting("coords_format").setMode("INTEGER");
        module.setting("show_labels").setBool(false);
        assertEquals(Arrays.asList("1, 2, 3 S", "60", "42ms"),
                module.lines(1.4, 2.2, 3.1, 0f, 60, 42));
        assertTrue(module.showPing());
        assertFalse(module.showLabels());
        assertEquals("INTEGER", module.coordsFormat());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
        assertEquals(10, module.fontSize());
    }

    @Test
    void reachDisplayDecimalsLabelAndColorMode() {
        ReachDisplayModule module = new ReachDisplayModule();
        module.setEnabled(true);
        module.setting("show_seconds").setBool(false);
        module.setting("decimals").setNumber(3);
        module.setting("show_label").setBool(false);
        module.onAttack(3.14159, 1_000_000_000L);
        assertEquals("3.142", module.line(1_500_000_000L));
        module.setting("show_label").setBool(true);
        module.setting("show_seconds").setBool(true);
        assertEquals("Reach 3.142 0.50s", module.line(1_500_000_000L));

        module.setting("color_mode").setMode("DISTANCE");
        assertEquals(0xFFFF5555, module.resolvedColor(3.2));
        assertEquals(module.color(), module.resolvedColor(2.0));
        assertTrue(module.showLabel());
        assertEquals(3, module.decimals());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
    }

    @Test
    void watermarkVersionSingleLineAndStyle() {
        WatermarkModule module = new WatermarkModule();
        module.setEnabled(true);
        module.setting("show_version").setBool(true);
        module.setting("version").setText("1.2");
        module.setting("layout").setMode("SINGLE_LINE");
        module.setting("separator").setText(" - ");
        assertEquals(Collections.singletonList("AAC 1.2 - FPS 120 - Ping 35ms - 00:00:00"),
                module.lines(120, 35, 0L, "UTC"));
        assertEquals("1.2", module.version());
        assertTrue(module.showVersion());
        assertTrue(module.singleLine());
        assertEquals(" - ", module.separator());
        assertEquals(0xFF7C8CFF, module.color());
        assertEquals(1.0, module.opacity(), 0.0);
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
    }

    @Test
    void scoreboardCustomTitleLineLimitAndStyle() {
        ScoreboardModule module = new ScoreboardModule();
        module.setEnabled(true);
        assertEquals("NORMAL", module.setting("mode").asModeName());
        module.setting("mode").setMode("CUSTOM");
        module.setting("custom_title").setText("Arena");
        module.setting("max_lines").setNumber(2);
        ScoreboardModel model = module.parse(Arrays.asList("Title", "Player: 12", "Wins: 3"));
        assertEquals(Arrays.asList("Arena", "Player"), model.lines());

        module.setting("show_title").setBool(false);
        assertEquals(Arrays.asList("Player", "Wins"), module.parse(
                Arrays.asList("Title", "Player: 12", "Wins: 3")).lines());
        assertFalse(module.showTitle());
        assertEquals(2, module.maxLines());
        assertEquals("Arena", module.customTitle());
        assertEquals(0xFFFFFFFF, module.textColor());
        assertEquals(9, module.fontSize());
        assertEquals(HudLayout.Anchor.TOP_RIGHT, module.anchor());
    }

    @Test
    void chatFilterReplaceWordBoundaryRegexWhitelistAndGates() {
        ChatFilterModule module = new ChatFilterModule();
        module.setting("words").setText("bad,spam");
        module.setting("mode").setMode("REPLACE");
        module.setting("replacement").setText("[x]");
        assertEquals("a [x] day", module.apply("a bad day"));

        module.setting("boundary").setMode("WORD");
        assertTrue(module.matches("that is bad!"));
        assertFalse(module.matches("badge"));
        assertEquals("badge [x]!", module.apply("badge bad!"));

        module.setting("mode").setMode("CENSOR");
        module.setting("use_regex").setBool(true);
        module.setting("boundary").setMode("CONTAINS");
        module.setting("words").setText("s\\w+m");
        assertTrue(module.matches("sp4m"));
        assertEquals("hello ***", module.apply("hello sp4m"));

        module.setting("whitelist").setText("friendly");
        assertFalse(module.matches("friendly sp4m"));
        assertEquals("friendly sp4m", module.apply("friendly sp4m"));
        module.setting("whitelist").setText("");
        module.setting("prefix").setText("!");
        assertFalse(module.matches("sp4m"));
        assertTrue(module.matches("!sp4m"));
        assertEquals("sp4m", module.apply("sp4m"));
        module.setting("prefix").setText("");

        module.setting("use_regex").setBool(false);
        module.setting("words").setText("bad");
        module.setting("mode").setMode("CENSOR");
        module.setting("anti_spam").setBool(true);
        assertEquals("***", module.apply("bad"));
        assertEquals("", module.apply("bad"));
        module.setting("filter_commands").setBool(false);
        assertTrue(module.filterChannel(false));
        assertFalse(module.filterChannel(true));
        assertTrue(module.filterChat());
        assertFalse(module.notifyEnabled());
        assertEquals(0xFFFF5555, module.replacementColor());
    }

    @Test
    void nameProtectPrefixSuffixCaseSensitiveOnlyOthersAndRevealKey() {
        NameProtectModule module = new NameProtectModule();
        module.setRealName("Alex");
        module.setting("prefix").setText("<");
        module.setting("suffix").setText(">");
        assertEquals("<You> met <You>", module.protect("Alex met ALEX"));
        module.setting("case_sensitive").setBool(true);
        assertEquals("<You> met ALEX", module.protect("Alex met ALEX"));

        module.setting("case_sensitive").setBool(false);
        module.setting("prefix").setText("");
        module.setting("suffix").setText("");
        module.setting("only_others").setBool(true);
        assertEquals("Alex", module.protect("Alex"));
        assertFalse(module.protectsTarget(true));
        assertTrue(module.protectsTarget(false));

        module.setting("only_others").setBool(false);
        module.setting("replace_self").setBool(false);
        assertEquals("Alex", module.protect("Alex"));
        module.setting("replace_self").setBool(true);
        module.setting("reveal_key").setKey(42);
        assertTrue(module.isRevealed(true));
        assertFalse(module.isRevealed(false));
        assertEquals(42, module.revealKey());
        assertTrue(module.protectChat());
        assertTrue(module.protectTab());
        assertTrue(module.protectScoreboard());
        assertTrue(module.protectSigns());
        assertTrue(module.protectNametags());
        assertEquals(0xFFFFFFFF, module.color());
    }

    @Test
    void friendsListSyncAlertsAndDisplayAccessors() {
        FriendsModule module = new FriendsModule();
        assertEquals("", module.listText());
        assertTrue(module.addFriend("Alice"));
        assertEquals("Alice", module.listText());
        assertTrue(module.addFriend("Bob"));
        assertEquals("Alice,Bob", module.listText());
        module.setting("list").setText("Zoe, Sam");
        assertEquals(Arrays.asList("Zoe", "Sam"), module.friends());
        assertTrue(module.isFriend("zoe"));

        assertTrue(module.shouldAlert(true));
        module.setting("only_visible").setBool(true);
        assertFalse(module.shouldAlert(false));
        assertTrue(module.shouldAlert(true));
        assertTrue(module.shouldHighlight());
        module.setting("mode").setMode("ALERT");
        assertFalse(module.shouldHighlight());
        assertTrue(module.shouldAlert(true));

        module.setting("alert_sound").setBool(false);
        module.setting("alert_chat").setBool(false);
        module.setting("alert_cooldown").setNumber(7);
        module.setting("show_tab").setBool(false);
        module.setting("show_esp").setBool(false);
        module.setting("show_radar").setBool(false);
        module.setting("priority").setNumber(50);
        assertFalse(module.alertSound());
        assertFalse(module.alertChat());
        assertEquals(7.0, module.alertCooldown(), 0.0);
        assertFalse(module.showTab());
        assertFalse(module.showEsp());
        assertFalse(module.showRadar());
        assertTrue(module.onlyVisible());
        assertEquals(50, module.priority());
    }

    @Test
    void macrosModesRepeatChainCaseCooldownAndImportList() {
        MacrosModule module = new MacrosModule();
        module.add("home", "/warp home", 21);
        module.add("case", "/case", 22);
        module.setting("repeat").setNumber(2);
        assertEquals(Arrays.asList("/warp home", "/warp home"), module.expand("/home"));
        module.setting("repeat").setNumber(1);

        module.setting("mode").setMode("KEY");
        assertEquals(Collections.singletonList("/home"), module.expand("/home"));
        module.setting("mode").setMode("COMMAND");
        assertEquals(Collections.singletonList("!home"), module.expand("!home"));
        assertEquals(Collections.singletonList("/warp home"), module.expand("/home"));
        module.setting("mode").setMode("CHAT");

        module.setting("case_sensitive").setBool(false);
        assertEquals(Collections.singletonList("/case"), module.expand("/CASE"));

        module.add("first", "/second", 30);
        module.add("second", "done", 31);
        assertEquals(Collections.singletonList("/second"), module.expand("/first"));
        module.setting("allow_chain").setBool(true);
        assertEquals(Collections.singletonList("done"), module.expand("/first"));
        assertTrue(module.allowChain());
        assertFalse(module.caseSensitive());

        module.setting("cooldown").setNumber(500);
        assertTrue(module.canTrigger(21, 1000L));
        module.recordTrigger(21, 1000L);
        assertFalse(module.canTrigger(21, 1200L));
        assertTrue(module.canTrigger(21, 1500L));

        module.loadList("home2|/warp home2|40");
        assertNotNull(module.byKey(40));
        assertEquals("home2", module.byKey(40).name);
        assertEquals("CHAT", module.triggerMode());
        assertFalse(module.showNotification());
        assertFalse(module.cancelOwn());
        assertNotNull(module.listText());
    }

    @Test
    void duelInfoOptionsWireToModel() {
        DuelInfoModule module = new DuelInfoModule();
        module.setEnabled(true);
        module.begin("Alice", "Bob");
        module.setHealth(12.5, 7.0);
        module.setting("show_difference").setBool(true);
        module.setting("show_bars").setBool(true);
        assertEquals(Arrays.asList("Duel: Alice vs Bob", "You: 12.5 [======----]",
                "Enemy: 7.0 [====------]", "Diff: +5.5"), module.lines());

        module.setting("show_title").setBool(false);
        module.setting("show_names").setBool(false);
        assertEquals(Arrays.asList("You: 12.5 [======----]", "Enemy: 7.0 [====------]",
                "Diff: +5.5"), module.lines());
        assertTrue(module.showDifference());
        assertTrue(module.showBars());
        assertEquals(HudLayout.Anchor.TOP_LEFT, module.anchor());
        assertEquals(1.0, module.opacity(), 0.0);
        assertEquals(10, module.fontSize());
    }

    @Test
    void noClickDelayExtraTicksChanceAndGates() {
        NoClickDelayModule module = new NoClickDelayModule();
        module.setRngForTests(new Rng(1L));
        module.setChanceRngForTests(new Rng(2L));
        module.setting("min_clicks").setNumber(1);
        module.setting("max_clicks").setNumber(1);
        module.setting("delay_ticks").setNumber(10);
        module.setEnabled(true);
        long start = 1_000_000_000L;
        assertTrue(module.onClick(start));
        assertEquals(500, module.clicksUntilNext(start));
        assertFalse(module.canClick(start + 499_000_000L));
        assertEquals(1, module.clicksUntilNext(start + 499_000_000L));
        assertTrue(module.canClick(start + 500_000_000L));

        module.setting("chance").setNumber(0);
        assertTrue(module.onClick(start + 1L));
        assertEquals(0, module.clicksUntilNext(start + 1L));
        assertEquals(0.0, module.chance(), 0.0);
        assertEquals(10, module.delayTicks());

        module.setting("only_while_holding").setBool(true);
        assertFalse(module.shouldApply(false, true));
        assertTrue(module.shouldApply(true, true));
        module.setting("only_while_moving").setBool(true);
        assertFalse(module.shouldApply(true, false));
        module.setting("break_blocks").setBool(false);
        module.setting("use_items").setBool(false);
        assertFalse(module.shouldApplyFor(true, false));
        assertFalse(module.shouldApplyFor(false, true));
        assertTrue(module.shouldApplyFor(false, false));
        assertFalse(module.breakBlocks());
        assertFalse(module.useItems());
        assertEquals("LEGIT", module.modeName());
    }
}
