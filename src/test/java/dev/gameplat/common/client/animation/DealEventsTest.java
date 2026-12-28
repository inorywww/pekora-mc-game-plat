package dev.gameplat.common.client.animation;

import org.junit.Test;

import static org.junit.Assert.*;

public class DealEventsTest {
    @Test
    public void onlyLatestLaunchIsConsumedEvenAcrossStallsAndRepeatedSamples() {
        var timing = new DealTiming(28, 0, 50, 250);
        var events = new DealEvents();
        assertFalse(events.poll(timing, -1, 49));
        assertTrue(events.poll(timing, 0, 49));
        assertTrue(events.poll(timing, 420, 49));
        assertFalse(events.poll(timing, 420, 49));
        assertFalse(events.poll(timing, 50, 49));
        assertTrue(events.poll(timing, 1399, 49));
        assertFalse(new DealEvents().poll(timing, 1400, 49));
    }

    @Test
    public void lateLaunchDoesNotLeakIntoNextTickOrAnotherTable() {
        var timing = new DealTiming(4, 400, 360, 300);
        var first = new DealEvents();
        var other = new DealEvents();
        assertFalse(first.poll(timing, 399, 180));
        assertFalse(first.poll(timing, 581, 180));
        assertFalse(first.poll(timing, 580, 180));
        assertTrue(other.poll(timing, 580, 180));
        assertTrue(first.poll(timing, 760, 180));
        assertTrue(other.poll(timing, 760, 180));
    }
}
