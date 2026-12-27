package dev.gameplat.common.client.effect;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class EffectFrameTest {
    @Test
    public void slowFramesShareOneSampleAndReleaseTheClockForAudio() {
        assertEquals(99, EffectFrame.time(99));
        try {
            EffectFrame.begin(100);
            assertEquals(100, EffectFrame.time(101));
            assertEquals(100, EffectFrame.time(241));
            EffectFrame.begin(250);
            assertEquals(250, EffectFrame.time(258));
        } finally {
            EffectFrame.end();
        }
        assertEquals(301, EffectFrame.time(301));
    }
}
