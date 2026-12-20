package dev.gameplat.common.client.colorcards.ring;

import org.junit.Test;
import static org.junit.Assert.*;

public class RingTimerTest {
    @Test
    public void colorsUseAbsoluteTimeAcrossWindowLengths() {
        assertNotEquals(RingTimer.tint(10001), RingTimer.tint(10000));
        assertEquals(RingTimer.tint(10000), RingTimer.tint(5001));
        assertNotEquals(RingTimer.tint(5001), RingTimer.tint(5000));
        assertEquals(RingTimer.tint(0), RingTimer.tint(5000));
    }

    @Test
    public void localAndOpponentProgressKeepOnePixelUntilZero() {
        for (int size : new int[]{112, 128, 144, 160, 240}) {
            assertEquals(size, RingTimer.filled(size, 1));
            assertEquals(size / 2, RingTimer.filled(size, .5f));
            assertEquals(1, RingTimer.filled(size, .0001f));
            assertEquals(0, RingTimer.filled(size, 0));
        }
    }
}
