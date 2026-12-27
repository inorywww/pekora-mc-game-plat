package dev.gameplat.common.client.colorcards.audio;

import net.minecraft.sounds.SoundSource;
import org.junit.Test;

import static dev.gameplat.common.client.colorcards.audio.CardCue.*;
import static org.junit.Assert.*;

public class GestureSoundsTest {
    @Test
    public void oneSwipeDoesNotRestartTheSampleAtEveryCardOrMaskClicks() {
        var mixer = new GestureSounds();
        assertEquals(HOVER, mixer.accept(HOVER, 0));
        assertEquals(RIFFLE, mixer.accept(HOVER, 40));
        for (long t = 55; t < 280; t += 15) assertNull(mixer.accept(HOVER, t));
        assertEquals(SELECT, mixer.accept(SELECT, 280));
        assertNull(mixer.accept(SETTLE, 300));
        assertNull(mixer.accept(HOVER, 350));
        assertEquals(HOVER, mixer.accept(HOVER, 590));
        assertEquals(PETAL, mixer.accept(PETAL, 600));
        assertNull(mixer.accept(PETAL, 630));
        mixer.reset();
        assertEquals(HOVER, mixer.accept(HOVER, 650));
    }

    @Test
    public void localOnlyHasNoDistanceAndFixedReminderTimbres() {
        var mixer = new GestureSounds();
        int count = 0;
        for (var cue : values()) {
            if (cue.gesture) {
                count++;
                var sound = CardAudio.relative(cue, 1);
                assertTrue(sound.isRelative());
                assertEquals(SoundSource.PLAYERS, sound.getSource());
            } else assertThrows(IllegalArgumentException.class, () -> mixer.accept(cue, 0));
        }
        assertEquals(8, count);
        assertNotEquals(mixer.nextPitch(SELECT), mixer.nextPitch(SELECT), 0);
        assertEquals(1, mixer.nextPitch(RESPOND), 0);
        assertEquals(1, mixer.nextPitch(TURN), 0);
        assertEquals(1, mixer.nextPitch(WARNING), 0);
    }
}
