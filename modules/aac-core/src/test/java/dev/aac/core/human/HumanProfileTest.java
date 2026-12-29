package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HumanProfileTest {

    @Test
    void presetValuesMatchSpecification() {
        assertProfile(HumanProfile.LEGIT, 110.0, 0.80, 0.12, 60.0, 0.18, 0.05);
        assertProfile(HumanProfile.BALANCED, 170.0, 0.65, 0.18, 45.0, 0.14, 0.06);
        assertProfile(HumanProfile.AGGRESSIVE, 260.0, 0.45, 0.25, 35.0, 0.10, 0.07);
    }

    @Test
    void allProfilesAreSaneAndOrderedByAggressiveness() {
        HumanProfile[] profiles = HumanProfile.values();
        assertEquals(3, profiles.length);
        for (HumanProfile profile : profiles) {
            assertTrue(profile.aimSpeedDegPerSec() >= 50.0 && profile.aimSpeedDegPerSec() <= 500.0,
                    "aim speed out of sane range: " + profile);
            assertTrue(profile.aimSmoothness() > 0.0 && profile.aimSmoothness() <= 1.0,
                    "smoothness out of range: " + profile);
            assertTrue(profile.clickJitterPercent() > 0.0 && profile.clickJitterPercent() < 0.5,
                    "jitter out of range: " + profile);
            assertTrue(profile.clickMinDelayMs() >= 20.0 && profile.clickMinDelayMs() <= 200.0,
                    "min delay out of range: " + profile);
            assertTrue(profile.responseSeconds() >= 0.05 && profile.responseSeconds() <= 1.0,
                    "response seconds out of range: " + profile);
            assertTrue(profile.responseSpreadSeconds() > 0.0
                    && profile.responseSpreadSeconds() < profile.responseSeconds(),
                    "response spread out of range: " + profile);
        }
        assertTrue(HumanProfile.LEGIT.aimSpeedDegPerSec() < HumanProfile.BALANCED.aimSpeedDegPerSec());
        assertTrue(HumanProfile.BALANCED.aimSpeedDegPerSec() < HumanProfile.AGGRESSIVE.aimSpeedDegPerSec());
        assertTrue(HumanProfile.LEGIT.aimSmoothness() > HumanProfile.AGGRESSIVE.aimSmoothness());
        assertTrue(HumanProfile.LEGIT.clickJitterPercent() < HumanProfile.AGGRESSIVE.clickJitterPercent());
        assertTrue(HumanProfile.LEGIT.clickMinDelayMs() > HumanProfile.AGGRESSIVE.clickMinDelayMs());
    }

    @Test
    void profileCanDriveModelsEndToEnd() {
        HumanProfile profile = HumanProfile.BALANCED;
        Rng rng = new Rng(8080L);
        double delaySeconds = AimNoise.humanResponseDelaySeconds(
                rng, profile.responseSeconds(), profile.responseSpreadSeconds());
        assertTrue(delaySeconds >= profile.responseSeconds() - profile.responseSpreadSeconds() - 1.0e-12);
        assertTrue(delaySeconds <= profile.responseSeconds() + profile.responseSpreadSeconds() + 1.0e-12);

        RotationPath path = new RotationPath(rng, 0.0, 0.0, 30.0, 5.0,
                profile.aimSpeedDegPerSec(), profile.aimSmoothness());
        assertTrue(path.durationSeconds() >= 0.03);
        assertTrue(path.isFinished(path.durationSeconds()));

        long baseNanos = (long) (profile.clickMinDelayMs() * 1_000_000.0);
        long delayNanos = ClickTiming.nextDelayNanos(baseNanos, profile.clickJitterPercent(), rng);
        assertTrue(delayNanos >= 1_000_000L);
    }

    private static void assertProfile(HumanProfile profile, double speed, double smoothness,
                                      double jitter, double minDelayMs, double response,
                                      double spread) {
        assertEquals(speed, profile.aimSpeedDegPerSec(), 0.0, profile + " speed");
        assertEquals(smoothness, profile.aimSmoothness(), 0.0, profile + " smoothness");
        assertEquals(jitter, profile.clickJitterPercent(), 0.0, profile + " jitter");
        assertEquals(minDelayMs, profile.clickMinDelayMs(), 0.0, profile + " min delay");
        assertEquals(response, profile.responseSeconds(), 0.0, profile + " response");
        assertEquals(spread, profile.responseSpreadSeconds(), 0.0, profile + " spread");
    }
}
