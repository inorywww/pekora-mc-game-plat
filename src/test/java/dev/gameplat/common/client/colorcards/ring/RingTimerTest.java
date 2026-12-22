package dev.gameplat.common.client.colorcards.ring;

import org.junit.Test;
import static org.junit.Assert.*;

public class RingTimerTest {
    @Test
    public void colorsUseAbsoluteTimeAcrossWindowLengths() {
        for (float fraction : new float[]{.1f, .5f, 1f}) {
            for (int ms : new int[]{30000, 10001, 10000, 5001}) {
                assertEquals(0xFFFFC337, new TurnProgress(2, ms, fraction).tint());
            }
            for (int ms : new int[]{5000, 4999, 0}) {
                assertEquals(0xFFFF6033, new TurnProgress(2, ms, fraction).tint());
            }
        }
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
