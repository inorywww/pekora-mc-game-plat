package dev.gameplat.common.client.colorcards.input;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class TableRecenterTest {
    @Test
    public void shortArcIsSmoothAndFrameRateIndependent() {
        var start = new TableAim(179, -45);
        var end = new TableAim(181, 45);
        var flight = new TableRecenter.Flight(UUID.randomUUID(), UUID.randomUUID(), start, 1000);
        assertEquals(start, flight.at(end, 999));
        assertEquals(new TableAim(180, 0), flight.at(end, 1125));
        for (int fps : new int[]{10, 30, 60, 144}) {
            float previous = start.pitch();
            for (int i = 0; i <= fps; i++) {
                int elapsed = i * 1000 / fps;
                var angle = flight.at(end, 1000 + elapsed);
                assertTrue(angle.pitch() >= previous);
                assertTrue(angle.yaw() >= 179 && angle.yaw() <= 181);
                if (elapsed >= 250) assertEquals(end, angle);
                previous = angle.pitch();
            }
        }
    }
}
