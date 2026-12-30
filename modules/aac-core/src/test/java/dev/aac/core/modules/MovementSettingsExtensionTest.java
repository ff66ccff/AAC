package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the extended movement module settings and their decision wiring. */
class MovementSettingsExtensionTest {
    @Test
    void sprintPauseChanceAndRequestDelayAreApplied() {
        SprintModule module = new SprintModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        game.forwardKey = true;

        module.setting("pause_on_use").setBool(true);
        game.useKey = true;
        module.onTick(game);
        assertFalse(game.sprinting);
        assertFalse(module.lastWanted());

        game.useKey = false;
        game.attackKey = true;
        module.setting("pause_on_use").setBool(false);
        module.setting("pause_on_attack").setBool(true);
        module.onTick(game);
        assertFalse(game.sprinting);

        game.attackKey = false;
        module.setting("pause_on_attack").setBool(false);
        module.setting("request_delay").setNumber(2.0);
        module.setRngForTests(new Rng(5L));
        module.setting("chance").setNumber(100.0);
        game.tick();
        module.onTick(game);
        assertTrue(game.sprinting);
        game.sprinting = false;
        game.tick();
        module.onTick(game);
        assertFalse(game.sprinting);
        game.tick();
        module.onTick(game);
        assertTrue(game.sprinting);
    }

    @Test
    void strafeUsesAirGroundStrengthBoostModeAndStrictMovement() {
        StrafeModule module = new StrafeModule();
        module.setEnabled(true);
        module.setting("air_strength").setNumber(0.5);
        double[] air = module.adjustMotion(1.0, 0.0, false);
        assertEquals(0.5, air[0], 1e-9);

        module.setting("ground_strength").setNumber(0.8);
        double[] ground = module.adjustMotion(1.0, 0.0, true);
        assertEquals(0.8, ground[0], 1e-9);

        module.setting("only_while_airborne").setBool(true);
        double[] blocked = module.adjustMotion(1.0, 1.0, true);
        assertArrayEquals(new double[] {1.0, 1.0}, blocked, 1e-9);

        module.setting("air_strength").setNumber(1.0);
        module.setting("boost_mode").setMode("BOTH");
        double[] both = module.adjustMotion(1.0, 1.0, false);
        assertEquals(1.25, both[0], 1e-9);
        assertEquals(1.25, both[1], 1e-9);

        module.setting("strict_movement").setBool(true);
        assertArrayEquals(new double[] {0.0, 0.0},
                module.applyStrictMovement(0.3, -0.2, false), 1e-9);
        assertArrayEquals(new double[] {0.3, -0.2},
                module.applyStrictMovement(0.3, -0.2, true), 1e-9);
    }

    @Test
    void noJumpDelaySupportsRandomWindowChanceAndConditions() {
        NoJumpDelayModule module = new NoJumpDelayModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        game.jumpKey = true;
        module.setting("delay").setNumber(2.0);
        module.setting("mode").setMode("RANDOM");
        module.setting("max_delay").setNumber(4.0);
        module.setRngForTests(new Rng(11L));
        assertTrue(module.canJump(game));

        module.setting("mode").setMode("FIXED");
        module.setting("chance").setNumber(0.0);
        game.tick();
        game.tick();
        assertTrue(module.canJump(game));

        module.setting("chance").setNumber(100.0);
        module.setting("pause_on_sneak").setBool(true);
        game.sneaking = true;
        assertTrue(module.canJump(game));
        module.setting("only_while_forward").setBool(true);
        game.forwardKey = false;
        assertTrue(module.canJump(game));
        game.forwardKey = true;
        module.setting("pause_on_sneak").setBool(false);
        game.tick();
        game.tick();
        assertTrue(module.canJump(game));
    }

    @Test
    void fakeLagHonorsMovementFlushConditionsAndAccessors() {
        FakeLagModule module = new FakeLagModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("only_while_moving").setBool(true);
        assertFalse(module.shouldLag(false, game));
        game.forwardKey = true;
        game.attackKey = true;
        module.setting("flush_on_attack").setBool(true);
        assertFalse(module.shouldLag(false, game));
        game.attackKey = false;
        game.hurtTime = 5;
        module.setting("flush_on_damage").setBool(true);
        assertFalse(module.shouldLag(false, game));
        game.hurtTime = 0;
        assertTrue(module.shouldLag(false, game));

        module.setting("pulse").setNumber(150.0);
        module.setting("max_packets").setNumber(25.0);
        assertEquals(150, module.pulseMillis());
        assertEquals(25, module.maxPackets());
    }

    @Test
    void bridgeAssistFiltersPitchAirChanceAndExposesAccessors() {
        BridgeAssistModule module = new BridgeAssistModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        game.pitch = 20.0f;
        module.setting("min_pitch").setNumber(30.0);
        assertFalse(module.shouldSneak(true, true, false, game));
        game.pitch = 40.0f;
        assertTrue(module.shouldSneak(true, true, false, game));

        game.tick();
        module.setting("delay").setNumber(0.0);
        module.setting("air_sneak").setBool(true);
        assertTrue(module.shouldSneak(false, true, false, game));

        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldSneak(true, true, false, game));
        module.setting("blocks_only").setBool(true);
        module.setting("sprint_pause").setBool(true);
        assertTrue(module.blocksOnly());
        assertTrue(module.sprintPause());
    }

    @Test
    void scaffoldMovingAirConditionsAndAccessorsWork() {
        ScaffoldModule module = new ScaffoldModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("only_while_moving").setBool(true);
        assertFalse(module.shouldPlace(game));
        game.forwardKey = true;
        assertTrue(module.shouldPlace(game));

        module.onDisable();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("allow_air").setBool(true);
        TestGame air = new TestGame();
        air.forwardKey = true;
        air.y = 64.5;
        assertTrue(module.shouldPlace(air));

        module.setting("timer").setNumber(1.5);
        module.setting("auto_switch").setBool(true);
        assertEquals(1.5f, module.timerSpeed(), 1e-6f);
        assertTrue(module.autoSwitch());
    }

    @Test
    void antiAfkRandomIntervalPitchAndActions() {
        AntiAfkModule module = new AntiAfkModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("max_interval").setNumber(30.0);
        module.setRngForTests(new Rng(3L));
        assertFalse(module.shouldAct(0L, game));
        assertFalse(module.shouldAct(19_000_000_000L, game));
        assertTrue(module.shouldAct(31_000_000_000L, game));

        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldAct(70_000_000_000L, game));

        module.setting("mode").setMode("STATIC");
        module.setting("pitch_range").setNumber(10.0);
        assertEquals(15.0f, module.nextPitch(5.0f), 0.0f);
        assertEquals(90.0f, module.nextPitch(85.0f), 0.0f);
        assertEquals(-75.0f, module.nextPitch(-85.0f), 0.0f);

        module.setting("swap_slot").setBool(true);
        module.setting("move").setBool(true);
        assertTrue(module.moveEnabled());
        assertTrue(module.performAction(game));
    }

    @Test
    void autoPearlMaxDistanceSneakDelayAndAccessors() {
        AutoPearlModule module = new AutoPearlModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("max_distance").setNumber(12.0);
        module.setting("delay").setNumber(0.0);
        module.setting("max_delay").setNumber(0.0);
        assertFalse(module.shouldThrow(13.0, false, false, 1, game));
        assertTrue(module.shouldThrow(10.0, false, false, 1, game));

        module.setting("only_while_sneaking").setBool(true);
        game.tick();
        assertFalse(module.shouldThrow(10.0, false, false, 1, game));
        assertTrue(module.shouldThrow(10.0, false, true, 1, game));

        module.setting("auto_switch").setBool(true);
        module.setting("silent_aim").setBool(true);
        assertTrue(module.autoSwitch());
        assertTrue(module.silentAim());
    }

    @Test
    void blockInOrdersOffsetsAndExposesAccessors() {
        BlockInModule module = new BlockInModule();
        module.setting("blocks").setNumber(1.0);
        module.setting("order").setMode("REVERSE");
        assertArrayEquals(new int[] {-1, 0, 1, 0}, module.orderedOffsets());

        module.setting("blocks").setNumber(2.0);
        module.setting("order").setMode("RANDOM");
        module.setRngForTests(new Rng(4L));
        int[] random = module.orderedOffsets();
        assertEquals(8, random.length);

        module.setting("rotation").setMode("SILENT");
        module.setting("swing").setBool(false);
        module.setting("auto_switch").setBool(true);
        module.setting("block_filter").setText("obsidian,stone");
        assertEquals("SILENT", module.rotationMode());
        assertFalse(module.swingEnabled());
        assertTrue(module.autoSwitch());
        assertEquals("obsidian,stone", module.blockFilter());
    }

    @Test
    void timerOnlyWhileMovingCombatPulseAndPauseOnUse() {
        TimerModule module = new TimerModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("mode").setMode("STATIC");
        module.setting("speed").setNumber(1.5);
        module.setting("only_while_moving").setBool(true);
        assertEquals(1.0f, module.speedMultiplier(game));
        game.forwardKey = true;
        assertEquals(1.5f, module.speedMultiplier(game));

        module.setting("only_while_combat").setBool(true);
        assertEquals(1.0f, module.speedMultiplier(game));
        game.attackKey = true;
        assertEquals(1.5f, module.speedMultiplier(game));

        game.attackKey = false;
        module.setting("only_while_combat").setBool(false);
        module.setting("pause_on_use").setBool(true);
        game.useKey = true;
        assertEquals(1.0f, module.speedMultiplier(game));
        game.useKey = false;

        module.setting("pulse_ticks").setNumber(2.0);
        game.ticks = 2L;
        assertEquals(1.0f, module.speedMultiplier(game));
        game.ticks = 4L;
        assertEquals(1.5f, module.speedMultiplier(game));
    }

    @Test
    void noSlowItemFiltersMovementSneakAndAccessors() {
        NoSlowModule module = new NoSlowModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("allow_consume").setBool(false);
        assertFalse(module.shouldKeepSprinting(true, true, "CONSUME", game));
        assertTrue(module.shouldKeepSprinting(true, true, "BLOCKING", game));
        module.setting("allow_bow").setBool(false);
        assertFalse(module.shouldKeepSprinting(true, true, "BOW", game));

        module.setting("only_while_moving").setBool(true);
        assertFalse(module.shouldKeepSprinting(true, true, "OTHER", game));
        game.backKey = true;
        assertTrue(module.shouldKeepSprinting(true, true, "OTHER", game));

        module.setting("pause_on_sneak").setBool(true);
        game.sneaking = true;
        assertFalse(module.shouldKeepSprinting(true, true, "OTHER", game));
        module.setting("slow_amount").setNumber(30.0);
        assertEquals(30.0, module.slowAmount(), 0.0);
    }

    @Test
    void antiVoidSpeedPredictionAndAccessors() {
        AntiVoidModule module = new AntiVoidModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("min_fall_speed").setNumber(1.0);
        assertFalse(module.shouldSave(false, 64.0, -0.5, game));
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));

        module.setting("predict_ticks").setNumber(5.0);
        game.tick();
        game.tick();
        assertTrue(module.shouldSave(false, 67.0, -1.0, game));
        module.setting("auto_water").setBool(true);
        assertTrue(module.autoWater());
    }

    @Test
    void noFallPauseMinTicksAndAccessors() {
        NoFallModule module = new NoFallModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        module.setting("min_fall_ticks").setNumber(2.0);
        assertFalse(module.shouldReset(false, 4.0, game));
        assertTrue(module.shouldReset(false, 4.0, game));

        game.ticks = 3L;
        module.setting("pause_on_sneak").setBool(true);
        game.sneaking = true;
        assertFalse(module.shouldReset(false, 4.0, game));
        game.sneaking = false;
        module.setting("pause_on_use").setBool(true);
        game.useKey = true;
        assertFalse(module.shouldReset(false, 4.0, game));
        game.useKey = false;
        assertTrue(module.shouldReset(false, 4.0, game));

        module.setting("mlg_fallback").setBool(true);
        module.setting("ignore_elytra").setBool(true);
        assertTrue(module.mlgFallback());
        assertTrue(module.ignoreElytra());
    }

    @Test
    void safeWalkFiltersAndSneakRetention() {
        SafeWalkModule module = new SafeWalkModule();
        TestGame game = new TestGame();
        module.setEnabled(true);
        SafeWalkModel.SolidCheck air = (x, y, z) -> false;
        module.setting("min_pitch").setNumber(30.0);
        game.pitch = 10.0f;
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, air, game));
        game.pitch = 40.0f;
        assertTrue(module.shouldSneak(true, 0, 64, 0, 0, air, game));

        module.setting("only_while_sneaking").setBool(true);
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, air, game));
        game.sneaking = true;
        assertTrue(module.shouldSneak(true, 0, 64, 0, 0, air, game));

        module.setting("only_while_using").setBool(true);
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, air, game));
        game.useKey = true;
        module.setting("keep_sneak_ticks").setNumber(2.0);
        assertTrue(module.shouldSneak(true, 0, 64, 0, 0, air, game));
        game.tick();
        assertTrue(module.shouldSneak(true, 0, 64, 0, 0, (x, y, z) -> true, game));
        game.tick();
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, (x, y, z) -> true, game));

        module.setting("disable_on_forward").setBool(true);
        game.forwardKey = true;
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, air, game));
        module.setting("blocks_only").setBool(true);
        assertTrue(module.blocksOnly());
    }

    @Test
    void blinkContextChanceFlushAndAutoDisable() {
        BlinkModule module = new BlinkModule();
        module.setEnabled(true);
        module.setting("only_while_combat").setBool(true);
        module.onPacket(10L, false, false);
        assertEquals(0, module.pending());
        module.onPacket(10L, true, false);
        assertEquals(1, module.pending());

        module.setting("only_while_moving").setBool(true);
        module.onPacket(20L, true, false);
        assertEquals(1, module.pending());
        module.onPacket(20L, true, true);
        assertEquals(2, module.pending());

        module.setting("chance").setNumber(0.0);
        module.onPacket(30L, true, true);
        assertEquals(2, module.pending());

        module.setting("flush_on_attack").setBool(true);
        assertTrue(module.shouldFlush(true));
        assertFalse(module.shouldFlush(false));
        module.setting("auto_disable").setNumber(40.0);
        assertEquals(40, module.autoDisableTicks());
    }

    @Test
    void mlgExposesWaterBucketBridgeSettings() {
        MLGModule module = new MLGModule();
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertFalse(module.pickupWater());
        assertFalse(module.autoSwitch());
        assertFalse(module.silentAim());
        assertEquals(90.0f, module.aimPitch(), 0.0f);
        assertTrue(module.restoreRotation());

        module.setting("pickup_water").setBool(true);
        module.setting("auto_switch").setBool(true);
        module.setting("silent_aim").setBool(true);
        module.setting("aim_pitch").setNumber(75.0);
        module.setting("restore_rotation").setBool(false);
        assertTrue(module.pickupWater());
        assertTrue(module.autoSwitch());
        assertTrue(module.silentAim());
        assertEquals(75.0f, module.aimPitch(), 0.0f);
        assertFalse(module.restoreRotation());
        assertFalse(module.staticMode());
        module.setRngForTests(new Rng(33L));
        Rng expected = new Rng(33L);
        for (int i = 0; i < 10; i++) {
            float pitch = module.nextAimPitch();
            float want = (float) expected.range(81.0, 84.0);
            assertEquals(want, pitch, 1.0e-5f);
            assertTrue(pitch >= 81.0f && pitch <= 84.0f);
        }
        module.setting("silent_aim").setBool(false);
        module.setRngForTests(new Rng(34L));
        Rng expectedNormal = new Rng(34L);
        for (int i = 0; i < 5; i++) {
            assertEquals((float) expectedNormal.range(72.0, 78.0), module.nextAimPitch(), 1.0e-5f);
        }
        module.setting("silent_aim").setBool(true);
        assertEquals(90.0f, module.nextAimPitch(false), 0.0f);
        module.setRngForTests(new Rng(35L));
        float forwardPitch = module.nextAimPitch(true);
        assertTrue(forwardPitch >= 81.0f && forwardPitch <= 84.0f);
        module.setting("mode").setMode("STATIC");
        assertTrue(module.staticMode());
        assertEquals(75.0f, module.nextAimPitch(), 0.0f);
        assertEquals(75.0f, module.nextAimPitch(false), 0.0f);
    }

    /** Minimal game double exposing optional capabilities used by movement tests. */
    private static final class TestGame implements dev.aac.core.game.GameApi {
        boolean inGame = true;
        boolean inWorld = true;
        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        float health = 20.0f;
        int hurtTime;
        boolean sprinting;
        boolean attackKey;
        boolean useKey;
        boolean forwardKey;
        boolean backKey;
        boolean jumpKey;
        boolean sneaking;
        int selectedSlot;
        int sprintSetCalls;
        long ticks;

        @Override public boolean inGame() { return inGame; }
        @Override public boolean inWorld() { return inWorld; }
        @Override public double playerX() { return x; }
        @Override public double playerY() { return y; }
        @Override public double playerZ() { return z; }
        @Override public float yaw() { return yaw; }
        @Override public float pitch() { return pitch; }
        @Override public void setYaw(float value) { yaw = value; }
        @Override public void setPitch(float value) { pitch = value; }
        @Override public float playerHealth() { return health; }
        @Override public int playerHurtTime() { return hurtTime; }
        @Override public boolean isSprinting() { return sprinting; }
        @Override public void setSprinting(boolean value) { sprinting = value; sprintSetCalls++; }
        @Override public boolean attackKeyDown() { return attackKey; }
        @Override public boolean useKeyDown() { return useKey; }
        @Override public boolean forwardKeyDown() { return forwardKey; }
        @Override public boolean backKeyDown() { return backKey; }
        @Override public boolean jumpKeyDown() { return jumpKey; }
        @Override public boolean isSneaking() { return sneaking; }
        @Override public void setSneaking(boolean value) { sneaking = value; }
        @Override public int selectedSlot() { return selectedSlot; }
        @Override public void setSelectedSlot(int slot) { selectedSlot = slot; }
        @Override public void jump() { jumpKey = true; }
        @Override public void swing() { }
        @Override public void leftClick() { }
        @Override public void rightClick() { }
        @Override public int fps() { return 60; }
        @Override public long tickCount() { return ticks; }
        @Override public void chat(String text) { }
        @Override public void notify(String text) { }

        void tick() {
            ticks++;
        }
    }
}