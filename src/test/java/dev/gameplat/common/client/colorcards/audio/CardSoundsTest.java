package dev.gameplat.common.client.colorcards.audio;

import com.google.gson.JsonParser;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundSource;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;

import static org.junit.Assert.*;

public class CardSoundsTest {
    @Test
    public void missingEventOrEmptyResourcePackOverrideStaysSilent() {
        assertFalse(CardAudio.available(null));
        assertFalse(CardAudio.available(new WeighedSoundEvents(CardCue.SELECT.id, null)));
        assertFalse(CardAudio.available(new WeighedSoundEvents(CardCue.DRAW.id, null)));
    }

    @Test
    public void distinctEventsResolveToPackagedMonoVorbis() throws IOException {
        String base = "/assets/" + GamePlat.MOD_ID + "/";
        try (var input = getClass().getResourceAsStream(base + "sounds.json")) {
            assertNotNull(input);
            var manifest = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            var keys = new HashSet<String>();
            for (var cue : CardCue.values()) {
                assertEquals(GamePlat.MOD_ID, cue.id.getNamespace());
                String key = cue.id.getPath();
                assertTrue(keys.add(key));
                assertTrue(cue.volume > 0 && cue.volume <= 1);
                var bank = manifest.getAsJsonObject(key).getAsJsonArray("sounds");
                assertEquals(1, bank.size());
                var entry = bank.get(0).getAsJsonObject();
                if (cue == CardCue.DEAL || cue == CardCue.SLAM) {
                    assertTrue(key, entry.has("preload") && entry.get("preload").getAsBoolean());
                }
                String name = key.replace('.', '/');
                assertEquals(GamePlat.MOD_ID + ":" + name, entry.get("name").getAsString());
                if (cue.source == SoundSource.BLOCKS) assertEquals(8, entry.get("attenuation_distance").getAsInt());
                else assertEquals(SoundSource.PLAYERS, cue.source);
                try (var ogg = getClass().getResourceAsStream(base + "sounds/" + name + ".ogg")) {
                    assertNotNull(name, ogg);
                    byte[] header = ogg.readNBytes(44);
                    assertEquals(44, header.length);
                    assertEquals("OggS", new String(header, 0, 4, StandardCharsets.US_ASCII));
                    assertEquals("vorbis", new String(header, 29, 6, StandardCharsets.US_ASCII));
                    assertEquals(1, header[39]);
                }
            }
            assertEquals(CardCue.values().length, keys.size());
            assertEquals(keys.size(), manifest.keySet().stream().filter(key -> key.startsWith("color_cards.")).count());
        }
    }
}
