package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.After;
import org.junit.Test;

import java.util.HashSet;

import static org.junit.Assert.*;

public class PokerFaceTest {
    @After
    public void clear() {
        UiTexture.clearCache();
    }

    @Test
    public void allFacesHaveDistinctPathsAndReadableFallbacks() {
        var labels = new HashSet<String>();
        for (var card : PokerCard.deck()) {
            var face = PokerFace.resolve(card, id -> true);
            assertEquals("pekora_game_plat:textures/gui/doudizhu/cards/" + card.id() + ".png",
                    face.texture().orElseThrow().toString());
            if (card.rank().isJoker()) {
                var key = ((TranslatableContents) face.label().getContents()).getKey();
                assertEquals("gui.pekora_game_plat.doudizhu." + card.id(), key);
                assertTrue(labels.add(key));
            } else {
                assertTrue(labels.add(face.label().getString()));
            }
        }
        assertEquals(54, labels.size());
        assertTrue(labels.contains("10♦"));
        assertTrue(labels.contains("A♠"));
    }

    @Test
    public void individualOverrideCanBeAddedAndRemovedOnReload() {
        var heart = PokerCard.fromId("hearts_q");
        var club = PokerCard.fromId("clubs_q");
        var red = PokerFace.resolve(heart, id -> false);
        assertEquals("Q♥", red.label().getString());
        assertTrue(red.texture().isEmpty());
        UiTexture.clearCache();
        var override = PokerFace.resolve(heart, id -> id.getPath().endsWith("/hearts_q.png"));
        var black = PokerFace.resolve(club, id -> id.getPath().endsWith("/hearts_q.png"));
        assertTrue(override.texture().isPresent());
        assertTrue(black.texture().isEmpty());
        assertNotEquals(red.ink(), black.ink());
        assertEquals(red.ink(), PokerFace.resolve(PokerCard.fromId("big_joker"), id -> false).ink());
        assertEquals(black.ink(), PokerFace.resolve(PokerCard.fromId("small_joker"), id -> false).ink());
        UiTexture.clearCache();
        assertEquals(red, PokerFace.resolve(heart, id -> false));
    }
}
