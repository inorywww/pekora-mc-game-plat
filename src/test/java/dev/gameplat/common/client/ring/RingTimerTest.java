package dev.gameplat.common.client.ring;

import org.junit.Test;

import static org.junit.Assert.*;

public class RingTimerTest {
    @Test
    public void colorsUseAbsoluteTimeAcrossWindowLengths() {
        for (int ms : new int[]{60000, 30000, 10001, 10000, 5001}) {
            assertEquals(0xFFFFC337, RingTimer.tint(ms));
        }
        for (int ms : new int[]{5000, 4999, 0}) {
            assertEquals(0xFFFF6033, RingTimer.tint(ms));
        }
    }

    @Test
    public void onlyOrdinaryDecisionsWarnDuringTheLastFiveSeconds() {
        for (int ms : new int[]{3000, 1, 0}) {
            assertEquals(0xFFFFC337, new DecisionBar(true, ms, 0f).color());
            assertEquals(0xFFFF6033, new DecisionBar(false, ms, 0f).color());
        }
        assertEquals(0xFFFFC337, new DecisionBar(false, 5001, .2f).color());
        assertEquals(0xFFFF6033, new DecisionBar(false, 5000, .2f).color());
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
