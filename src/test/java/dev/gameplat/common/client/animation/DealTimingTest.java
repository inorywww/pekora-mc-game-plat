package dev.gameplat.common.client.animation;

import dev.gameplat.common.client.effect.EffectFrame;
import org.junit.Test;

import static org.junit.Assert.*;

public class DealTimingTest {
    @Test
    public void samplingIsIndependentOfFrameRateAndCountsCardsOnArrival() {
        var timing = new DealTiming(4, 400, 360, 300);
        assertEquals(1780, timing.lastArrival());
        for (int at : new int[]{2000, 400, 700, 699, 399, 1000, 1779, 1780, 0, -1}) {
            int launched = 0, landed = 0;
            for (int i = 0; i < 4; i++) {
                int start = 400 + i * 360;
                if (at >= start) launched++;
                if (at >= start + 300) landed++;
                assertEquals(Math.max(0, Math.min(1, (at - start) / 300f)), timing.progress(i, at), 0);
            }
            assertEquals(launched, timing.launched(at));
            assertEquals(landed, timing.landed(at));
        }
    }

    @Test
    public void slowFrameDoesNotSplitAHandBetweenTableAndHud() {
        var timing = new DealTiming(56, 0, 24, 250);
        try {
            EffectFrame.begin(249);
            assertEquals(11, timing.launched(EffectFrame.time(251)));
            assertEquals(0, timing.landed(EffectFrame.time(285)));
            EffectFrame.begin(298);
            assertEquals(3, timing.landed(EffectFrame.time(350)));
            assertEquals(1, timing.progress(2, EffectFrame.time(401)), 0);
        } finally {
            EffectFrame.end();
        }
        assertEquals(7, timing.landed(EffectFrame.time(401)));
        assertEquals(56, timing.landed(Long.MAX_VALUE));
        assertEquals(0, timing.launched(Long.MIN_VALUE));
    }

    @Test
    public void rejectsInvalidDurationsAndUnknownBatches() {
        assertThrows(IllegalArgumentException.class, () -> new DealTiming(0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new DealTiming(1, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new DealTiming(1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new DealTiming(1, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new DealTiming(2, 0, Integer.MAX_VALUE, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> new DealTiming(1, 0, 1, 1).progress(1, 0));
    }
}
