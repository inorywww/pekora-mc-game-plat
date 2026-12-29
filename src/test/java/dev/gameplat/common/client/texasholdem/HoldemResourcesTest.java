package dev.gameplat.common.client.texasholdem;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.gameplat.forge.GamePlat.MOD_ID;
import static org.junit.Assert.*;

public class HoldemResourcesTest {
    private static final String ASSETS = "/assets/" + MOD_ID + "/";

    @Test
    public void sharedPokerDeckExcludesOnlyTheTwoJokersAndUsesOneFixedBack() throws IOException {
        var ids = new HashSet<String>();
        for (var card : PokerCard.deck()) {
            assertTrue(ids.add(card.id()));
            checkCard(card.id());
        }
        assertEquals(54, ids.size());
        for (var card : HoldemCard.deck()) assertTrue(ids.remove(card.id()));
        assertEquals(Set.of("small_joker", "big_joker"), ids);
        checkCard("back");
    }

    private void checkCard(String id) throws IOException {
        var location = HoldemRenderer.texture(id);
        assertEquals(MOD_ID, location.getNamespace());
        assertEquals("textures/gui/doudizhu/cards/" + id + ".png", location.getPath());
        try (var in = getClass().getResourceAsStream(ASSETS + location.getPath())) {
            assertNotNull(id, in);
            var image = ImageIO.read(in);
            assertEquals(id, 64, image.getWidth());
            assertEquals(id, 96, image.getHeight());
        }
    }

    @Test
    public void scaledLongTableAndSharedChairHaveInventoryModelsAndLocalizedNames() throws IOException {
        String game = TexasHoldem.GAME.id().value();
        var item = json("models/item/" + game + "_table");
        var block = json("models/block/" + game + "_table");
        assertEquals(block.get("textures"), item.get("textures"));
        var display = item.getAsJsonObject("display");
        for (var mode : List.of("gui", "firstperson_righthand", "thirdperson_righthand", "ground")) {
            var scale = display.getAsJsonObject(mode).getAsJsonArray("scale");
            assertEquals(3, scale.size());
            for (var axis : scale) {
                assertTrue(axis.getAsFloat() > 0 && axis.getAsFloat() < .5f);
                assertEquals(scale.get(0), axis);
            }
        }
        assertEquals(MOD_ID + ":block/game_chair", json("models/item/game_chair").get("parent").getAsString());
        assertTrue(json("models/block/game_chair").getAsJsonArray("elements").size() > 0);
        for (String locale : List.of("zh_cn", "en_us")) {
            var lang = json("lang/" + locale);
            for (String name : List.of("block." + MOD_ID + "." + game + "_table", "block." + MOD_ID + ".game_chair",
                    "game." + MOD_ID + "." + game, "gui." + MOD_ID + "." + game + ".dealer")) {
                assertTrue(locale + " " + name, lang.has(name) && !lang.get(name).getAsString().isBlank());
            }
        }
    }

    @Test
    public void recoverySeatAndScoreLabelsAreLocalized() throws IOException {
        for (String locale : List.of("zh_cn", "en_us")) {
            var lang = json("lang/" + locale);
            for (String key : List.of("managed", "confirm_replace_maid", "texas_holdem.confirm_replace",
                    "texas_holdem.away", "texas_holdem.missing", "texas_holdem.score", "texas_holdem.score_summary",
                    "texas_holdem.hand_limit", "texas_holdem.bust", "texas_holdem.final_balance", "texas_holdem.match_net",
                    "texas_holdem.ranked", "texas_holdem.unranked", "board.holdem.open", "board.holdem.title",
                    "board.holdem.net", "board.holdem.mine", "board.holdem.summary")) {
                assertFalse(locale + " " + key, lang.get("gui." + MOD_ID + "." + key).getAsString().isBlank());
            }
        }
    }

    @Test
    public void oddChipCaptionNamesOneRecipientWithoutPromisingAnExtraChipToEveryone() throws IOException {
        var name = Component.literal("Alex");
        var line = (TranslatableContents) HoldemSettlementText.oddChips(1, name).getContents();
        assertArrayEquals(new Object[]{name}, line.getArgs());
        assertEquals("多出的 1 枚给Alex。",
                json("lang/zh_cn").get(line.getKey()).getAsString().formatted(name.getString()));
        assertEquals("The odd chip goes to Alex.",
                json("lang/en_us").get(line.getKey()).getAsString().formatted(name.getString()));
    }

    @Test
    public void multipleOddChipsStillExplainOnePerRecipient() throws IOException {
        var names = Component.literal("Alex  ·  Sam");
        var line = (TranslatableContents) HoldemSettlementText.oddChips(2, names).getContents();
        assertArrayEquals(new Object[]{2, names}, line.getArgs());
        assertEquals("多出的 2 枚给 Alex  ·  Sam，每人多得 1 枚。",
                json("lang/zh_cn").get(line.getKey()).getAsString().formatted(2, names.getString()));
        assertTrue(json("lang/en_us").get(line.getKey()).getAsString().formatted(2, names.getString())
                .contains("Alex  ·  Sam, one each"));
    }

    private JsonObject json(String path) throws IOException {
        try (var in = getClass().getResourceAsStream(ASSETS + path + ".json")) {
            assertNotNull(path, in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
