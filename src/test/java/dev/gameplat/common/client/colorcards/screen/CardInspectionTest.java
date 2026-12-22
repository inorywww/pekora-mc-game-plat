package dev.gameplat.common.client.colorcards.screen;

import com.google.gson.JsonParser;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

import static dev.gameplat.engine.games.colorcards.card.CardKind.*;
import static org.junit.Assert.*;

public class CardInspectionTest {
    @Test
    public void inspectionTitlesCoverAllFacesInBothLanguages() throws IOException {
        for (String lang : new String[]{"zh_cn", "en_us"}) {
            try (var stream = getClass().getResourceAsStream("/assets/pekora_game_plat/lang/" + lang + ".json")) {
                var labels = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (var card : StandardDeck.cards()) {
                    var title = CardInspection.title(card);
                    if (card.kind() == NUMBER) assertEquals(String.valueOf(card.number()), title.getString());
                    else {
                        var key = ((TranslatableContents) title.getContents()).getKey();
                        assertFalse(labels.get(key).getAsString().isBlank());
                    }
                }
            }
        }
    }

    @Test
    public void dwellFollowsPhysicalCardAndResetsOnExit() {
        var tooltip = new CardInspection();
        assertFalse(tooltip.showDescription("a", WILD, 1));
        assertFalse(tooltip.showDescription("a", WILD, 800));
        assertTrue(tooltip.showDescription("a", WILD, 801));
        assertFalse(tooltip.showDescription("b", WILD, 802));
        tooltip.reset();
        assertFalse(tooltip.showDescription("b", WILD, 2000));
        assertFalse(tooltip.showDescription("c", NUMBER, 2100));
        assertFalse(tooltip.showDescription("c", NUMBER, 3000));
    }

    @Test
    public void clickSuppressesTheSamePhysicalCardUntilExit() {
        var tip = new CardInspection();
        tip.showDescription("one", SHIELD, 0);
        assertTrue(tip.showDescription("one", SHIELD, 800));
        tip.dismiss();
        assertFalse(tip.showDescription("one", SHIELD, 5000));
        assertFalse(tip.showDescription("two", SHIELD, 5100));
        assertTrue(tip.showDescription("two", SHIELD, 5900));
        tip.reset();
        assertFalse(tip.showDescription("two", SHIELD, 8000));
    }

    @Test
    public void descriptionClearsActionRowAndBothRowsOfCards() {
        for (int width : new int[]{320, 427, 854}) {
            for (int y : new int[]{314, 390}) {
                var face = new HandFace(width / 2 - 20, y, 41, 60, true, 0);
                var box = CardInspection.place(face, 334, 118, 26, width, 480);
                assertTrue(box.y() + 26 < 314);
                assertTrue(box.y() + 26 < 290 || box.x() + 118 <= width / 2 - 117
                        || box.x() >= width / 2 + 117);
            }
        }
    }

    @Test
    public void wrappedHintStaysInsideBothEdgesAndClearsCard() {
        for (int width : new int[]{160, 320, 640}) {
            int w = CardInspection.wrapWidth(width) + 10;
            for (int x : new int[]{0, width - 41}) {
                for (int y : new int[]{0, 160}) {
                    var face = new HandFace(x, y, 41, 60, true, 0);
                    var box = CardInspection.place(face, 170, w, 35, width, 240);
                    assertTrue(box.x() >= 4 && box.x() + w <= width - 4);
                    assertTrue(box.y() >= 4 && box.y() + 35 <= 236);
                    assertTrue(box.y() > y + face.height() || box.y() + 35 < y);
                }
            }
        }
    }
}
