package dev.gameplat.common.client.animation;

import org.junit.Test;

import static org.junit.Assert.*;

public class FlightCurveTest {
    @Test
    public void flightHasOneApexAndSettlesAtTheEndpointAcrossFrameRates() {
        for (int step : new int[]{1, 16, 50, 117, 399}) {
            float previous = 0;
            for (int elapsed = -step; elapsed <= 300 + step; elapsed += step) {
                float t = elapsed / 300f;
                float x = FlightCurve.ease(t);
                float y = FlightCurve.arc(t);
                assertTrue(x >= previous && x <= 1);
                assertTrue(y >= 0 && y <= 1);
                assertEquals(y, FlightCurve.arc(1 - t), 1e-6f);
                assertEquals(1, x + FlightCurve.ease(1 - t), 1e-6f);
                previous = x;
            }
            assertEquals(1, previous, 0);
        }
        assertEquals(1, FlightCurve.arc(.5f), 0);
        assertEquals(0, FlightCurve.arc(1.2f), 0);
        assertEquals(.15625f, FlightCurve.ease(.25f), 0);
    }
}
