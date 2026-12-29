package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompassModelTest {
    @Test
    void cardinalReturnsAllEightDirections() {
        assertEquals("S", CompassModel.cardinal(0.0f));
        assertEquals("SW", CompassModel.cardinal(45.0f));
        assertEquals("W", CompassModel.cardinal(90.0f));
        assertEquals("NW", CompassModel.cardinal(135.0f));
        assertEquals("N", CompassModel.cardinal(180.0f));
        assertEquals("NE", CompassModel.cardinal(225.0f));
        assertEquals("E", CompassModel.cardinal(270.0f));
        assertEquals("SE", CompassModel.cardinal(315.0f));
    }

    @Test
    void relativeYawWrapsIntoOpenClosedRange() {
        assertEquals(20.0f, CompassModel.relativeYaw(350.0f, 10.0f), 0.001f);
        assertEquals(-20.0f, CompassModel.relativeYaw(10.0f, 350.0f), 0.001f);
        assertEquals(180.0f, CompassModel.relativeYaw(0.0f, 180.0f), 0.001f);
        assertEquals(180.0f, CompassModel.relativeYaw(0.0f, -180.0f), 0.001f);
        assertEquals(180.0f, CompassModel.relativeYaw(180.0f, 0.0f), 0.001f);
    }

    @Test
    void markerPositionMapsEndpointsCenterAndClamps() {
        assertEquals(0.0f, CompassModel.markerPosition(0.0f, -180.0f, 200.0f)[0], 0.001f);
        assertEquals(100.0f, CompassModel.markerPosition(0.0f, 0.0f, 200.0f)[0], 0.001f);
        assertEquals(200.0f, CompassModel.markerPosition(0.0f, 180.0f, 200.0f)[0], 0.001f);
        assertEquals(150.0f, CompassModel.markerPosition(0.0f, -270.0f, 200.0f)[0], 0.001f);
        assertEquals(50.0f, CompassModel.markerPosition(0.0f, 270.0f, 200.0f)[0], 0.001f);
    }

    @Test
    void headerUsesDirectionAndNormalizedIntegerAngle() {
        assertEquals("Facing S (0)", CompassModel.header(0.0f));
        assertEquals("Facing W (90)", CompassModel.header(90.0f));
        assertEquals("Facing N (180)", CompassModel.header(-180.0f));
        assertEquals("Facing S (-10)", CompassModel.header(350.0f));
    }
}
