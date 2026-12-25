package dev.gameplat.common.client.doudizhu.audio;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.forge.GamePlat;
import net.minecraft.sounds.SoundSource;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class PokerSoundResourcesTest {
    private static final String BASE = "/assets/" + GamePlat.MOD_ID + "/";

    @Test
    public void sevenSharedEventsAndFourNewSubtitledMonoSoundsResolve() throws IOException {
        var manifest = json("sounds");
        var chinese = json("lang/zh_cn");
        var english = json("lang/en_us");
        var shared = new HashSet<String>();
        var custom = new HashSet<String>();
        for (var cue : PokerCue.values()) {
            String key = cue.id.getPath();
            assertEquals(GamePlat.MOD_ID, cue.id.getNamespace());
            assertTrue(cue.volume > 0 && cue.volume <= 1);
            var event = manifest.getAsJsonObject(key);
            var sounds = event.getAsJsonArray("sounds");
            assertEquals(1, sounds.size());
            var sound = sounds.get(0).getAsJsonObject();
            String file = key.replace('.', '/');
            assertEquals(GamePlat.MOD_ID + ":" + file, sound.get("name").getAsString());
            if (cue.source == SoundSource.BLOCKS) {
                assertEquals(8, sound.get("attenuation_distance").getAsInt());
            } else {
                assertEquals(SoundSource.PLAYERS, cue.source);
                assertFalse(sound.has("attenuation_distance"));
            }
            if (key.startsWith("doudizhu.")) {
                assertTrue(custom.add(key));
                assertEquals(SoundSource.BLOCKS, cue.source);
                String subtitle = event.get("subtitle").getAsString();
                assertEquals("subtitles." + GamePlat.MOD_ID + "." + key, subtitle);
                assertFalse(chinese.get(subtitle).getAsString().isBlank());
                assertFalse(english.get(subtitle).getAsString().isBlank());
            } else {
                assertTrue(shared.add(key));
            }
            try (var audio = getClass().getResourceAsStream(BASE + "sounds/" + file + ".ogg")) {
                assertNotNull(file, audio);
                byte[] header = audio.readNBytes(44);
                assertEquals(44, header.length);
                assertEquals("OggS", new String(header, 0, 4, StandardCharsets.US_ASCII));
                assertEquals("vorbis", new String(header, 29, 6, StandardCharsets.US_ASCII));
                assertEquals(1, header[39]);
                assertEquals(44100, ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(40));
            }
        }
        assertEquals(Set.of("color_cards.draw", "color_cards.place", "color_cards.turn", "color_cards.warning",
                "color_cards.announce", "color_cards.win", "color_cards.end"), shared);
        assertEquals(Set.of("doudizhu.airplane", "doudizhu.bomb", "doudizhu.rocket", "doudizhu.spring"), custom);
        assertEquals(4, manifest.keySet().stream().filter(key -> key.startsWith("doudizhu.")).count());
    }

    private static JsonObject json(String name) throws IOException {
        try (var stream = PokerSoundResourcesTest.class.getResourceAsStream(BASE + name + ".json")) {
            assertNotNull(name, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
