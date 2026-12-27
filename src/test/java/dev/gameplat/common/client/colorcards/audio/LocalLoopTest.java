package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate.Key;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class LocalLoopTest {
    @Test
    public void stormWindStaysOnTheLocalPlayerBusAndStopsWithoutATail() {
        var key = new Key(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO,
                new UUID(0, 10), new UUID(0, 11));
        var voice = new LocalLoop.Voice(CardCue.STORM_WIND, key, .45f);
        assertEquals(CardCue.STORM_WIND.id, voice.getLocation());
        assertEquals(SoundSource.PLAYERS, voice.getSource());
        assertEquals(SoundInstance.Attenuation.NONE, voice.getAttenuation());
        assertTrue(voice.isRelative() && voice.isLooping());
        assertEquals(0, voice.getDelay());
        assertFalse(CardCue.STORM_WIND.gesture);
        voice.setGain(.90f);
        voice.tick();
        assertFalse(voice.isStopped());
        voice.end();
        assertTrue(voice.isStopped());
        assertFalse(voice.isLooping());
    }
}
