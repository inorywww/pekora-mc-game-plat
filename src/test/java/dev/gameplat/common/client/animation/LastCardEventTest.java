package dev.gameplat.common.client.animation;

import dev.gameplat.common.client.effect.LastCardMarker;
import org.junit.Test;

import static org.junit.Assert.*;

public class LastCardEventTest {
    @Test
    public void noticeStartsAtLandingAndDoesNotReplayForALateViewer() {
        var event = new LastCardEvent<>(3, "A", 200, 400);
        assertTrue(event.matches(3, "A"));
        assertFalse(event.matches(1, "A"));
        assertFalse(event.matches(3, "B"));
        assertEquals(-1, event.age(399, 200));
        assertEquals(0, event.age(400, 200));
        assertEquals(LastCardMarker.STEADY, event.age(400, 201));
        assertTrue(new LastCardMarker(event.age(1899, 0)).notifying());
        assertFalse(new LastCardMarker(event.age(1900, 0)).notifying());
        assertThrows(IllegalArgumentException.class, () -> new LastCardEvent<>(1, "A", 20, 19));
    }
}
