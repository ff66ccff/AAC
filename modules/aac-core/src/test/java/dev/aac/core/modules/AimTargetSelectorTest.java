package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

class AimTargetSelectorTest {
    private static AimTargetSelector.Candidate candidate(String name, double x, double y, double z,
                                                         boolean player, boolean friend) {
        return new AimTargetSelector.Candidate(name, x, y, z, 20.0, player, friend);
    }

    @Test
    void choosesSmallestAngleAndKeepsFirstTie() {
        AimTargetSelector.Candidate side = candidate("side", 1.0, 0.0, 1.0, true, false);
        AimTargetSelector.Candidate firstTie = candidate("first", 0.0, 0.0, 1.0, true, false);
        AimTargetSelector.Candidate secondTie = candidate("second", 0.0, 0.0, 1.0, true, false);

        AimTargetSelector.Candidate result = AimTargetSelector.best(
                0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(side, firstTie, secondTie), 10.0, 90.0, false, false);

        assertSame(firstTie, result);
    }

    @Test
    void filtersByDistanceAndAcceptsFovBoundary() {
        AimTargetSelector.Candidate tooFar = candidate("far", 0.0, 0.0, 11.0, true, false);
        AimTargetSelector.Candidate outsideFov = candidate("outside", 1.0, 0.0, 1.0, true, false);
        double oneDegreeX = Math.tan(Math.toRadians(1.0));
        AimTargetSelector.Candidate boundary = candidate("boundary", oneDegreeX, 0.0, 1.0,
                true, false);

        AimTargetSelector.Candidate result = AimTargetSelector.best(
                0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(tooFar, outsideFov, boundary), 10.0, 0.0 + 0.0, false, false);

        assertNull(result);
        result = AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(tooFar, outsideFov, boundary), 10.0, 1.0, false, false);
        assertSame(boundary, result);
    }

    @Test
    void appliesPlayersOnlyAndIgnoreFriends() {
        AimTargetSelector.Candidate nonPlayer = candidate("mob", 0.0, 0.0, 1.0, false, false);
        AimTargetSelector.Candidate friend = candidate("friend", 0.0, 0.0, 1.0, true, true);
        AimTargetSelector.Candidate player = candidate("player", 1.0, 0.0, 1.0, true, false);

        AimTargetSelector.Candidate result = AimTargetSelector.best(
                0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(nonPlayer, friend, player), 10.0, 90.0, true, true);

        assertSame(player, result);
    }

    @Test
    void returnsNullForNullOrEmptyCandidatesAndNonPositiveFov() {
        AimTargetSelector.Candidate target = candidate("target", 0.0, 0.0, 1.0, true, false);

        assertNull(AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                null, 10.0, 90.0, false, false));
        assertNull(AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Collections.<AimTargetSelector.Candidate>emptyList(), 10.0, 90.0, false, false));
        assertNull(AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Collections.singletonList(target), 10.0, 0.0, false, false));
        assertNull(AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Collections.singletonList(target), 10.0, -1.0, false, false));
    }

    @Test
    void skipsNullCandidates() {
        AimTargetSelector.Candidate target = candidate("target", 0.0, 0.0, 1.0, true, false);

        AimTargetSelector.Candidate result = AimTargetSelector.best(
                0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(null, target), 10.0, 10.0, false, false);

        assertSame(target, result);
    }

    @Test
    void usesMinecraftYawForFrontAndBackTargets() {
        AimTargetSelector.Candidate front = candidate("front", 0.0, 0.0, 1.0, true, false);
        AimTargetSelector.Candidate back = candidate("back", 0.0, 0.0, -1.0, true, false);

        assertSame(front, AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(front, back), 10.0, 1.0, false, false));
        assertSame(back, AimTargetSelector.best(0.0, 0.0, 0.0, 180.0f, 0.0f,
                Arrays.asList(front, back), 10.0, 1.0, false, false));
        assertSame(back, AimTargetSelector.best(0.0, 0.0, 0.0, -180.0f, 0.0f,
                Collections.singletonList(back), 10.0, 1.0, false, false));
    }
}
